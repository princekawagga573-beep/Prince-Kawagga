const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any ANDRAX collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("demo_positions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("journal").doc("j1").set({
      userId: ALICE_UID,
      symbol: "EUR/USD",
      direction: "LONG",
      setupTag: "EMA Pullback",
      notes: "Unauthorized write",
      emotion: "DISCIPLINED",
      disciplineScore: 8,
      environmentTag: "DEMO",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's data", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("preferences").doc("settings").set({
      userId: ALICE_UID,
      environmentMode: "DEMO",
      demoBalanceUsd: 10000,
      demoLeverage: 100,
      exnessAccountType: "RAW_SPREAD",
      maxDailyLossPct: 5.0,
      maxRiskPerTradePct: 1.5,
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("preferences").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").update({
      demoBalanceUsd: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Preferences: create, update, and reject ghost fields or invalid leverage", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      environmentMode: "DEMO",
      demoBalanceUsd: 10000,
      demoLeverage: 100,
      exnessAccountType: "RAW_SPREAD",
      maxDailyLossPct: 5.0,
      maxRiskPerTradePct: 1.5,
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    ref.update({
      environmentMode: "REAL_READ_ONLY",
      demoLeverage: 200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    ref.update({
      demoLeverage: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Demo positions enforce DEMO environmentTag, terminal CLOSED lock, and reject real-money tags", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const posRef = aliceDb.collection("users").doc(ALICE_UID).collection("demo_positions").doc("pos_1");

  // Reject REAL environmentTag
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("demo_positions").doc("pos_bad").set({
      userId: ALICE_UID,
      symbol: "EUR/USD",
      side: "BUY",
      status: "OPEN",
      lotSize: 0.1,
      entryPrice: 1.085,
      spreadCostUsd: 0.4,
      commissionUsd: 0.7,
      realizedPnlUsd: 0,
      accountType: "RAW_SPREAD",
      environmentTag: "REAL",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Create valid DEMO position
  await assertSucceeds(
    posRef.set({
      userId: ALICE_UID,
      symbol: "EUR/USD",
      side: "BUY",
      status: "OPEN",
      lotSize: 0.1,
      entryPrice: 1.085,
      stopLoss: 1.080,
      takeProfit: 1.095,
      spreadCostUsd: 0.4,
      commissionUsd: 0.7,
      realizedPnlUsd: 0,
      accountType: "RAW_SPREAD",
      environmentTag: "DEMO",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Modify SL/TP while OPEN
  await assertSucceeds(
    posRef.update({
      stopLoss: 1.082,
      takeProfit: 1.098,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Close position cleanly
  const nowTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    posRef.update({
      status: "CLOSED",
      exitPrice: 1.092,
      realizedPnlUsd: 68.9,
      closeReason: "MANUAL",
      closedAt: nowTs,
      updatedAt: nowTs,
    })
  );

  // Terminal state lock: CLOSED position cannot be modified again
  await assertFails(
    posRef.update({
      realizedPnlUsd: 5000.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Signals, Watchlist, Journal, and Alerts enforce schema, ownership, and timestamp bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("EUR_USD").set({
      userId: ALICE_UID,
      symbol: "EUR/USD",
      displayName: "Euro / US Dollar",
      assetClass: "FOREX",
      pinned: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_1").set({
      userId: ALICE_UID,
      symbol: "EUR/USD",
      timeframe: "1h",
      action: "BUY",
      confidence: 78,
      marketCondition: "BULLISH",
      entryReferencePrice: 1.085,
      suggestedStopLoss: 1.081,
      suggestedTakeProfit: 1.093,
      rationale: "EMA 9 crossed above EMA 21 with RSI at 56 and bullish MACD histogram.",
      indicatorsSummary: "RSI 56.2 | MACD +0.0004 | ATR 0.0018",
      outcome: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_1").update({
      outcome: "HIT_TP",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal").doc("j_1").set({
      userId: ALICE_UID,
      symbol: "BTC/USD",
      direction: "LONG",
      setupTag: "Liquidity Sweep",
      notes: "Waited for 1h candle close above support.",
      emotion: "DISCIPLINED",
      disciplineScore: 9,
      pnlUsd: 145.5,
      environmentTag: "DEMO",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("alerts").doc("a_1").set({
      userId: ALICE_UID,
      symbol: "XAU/USD",
      condition: "PRICE_ABOVE",
      threshold: 2680.0,
      active: true,
      triggered: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("alerts").doc("a_future").set({
      userId: ALICE_UID,
      symbol: "XAU/USD",
      condition: "PRICE_ABOVE",
      threshold: 2700.0,
      active: true,
      triggered: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject @DocumentId "id" key injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal").doc("j_bad").set({
      id: "j_bad",
      userId: ALICE_UID,
      symbol: "BTC/USD",
      direction: "LONG",
      setupTag: "Test",
      notes: "Bad id key",
      emotion: "DISCIPLINED",
      disciplineScore: 5,
      environmentTag: "DEMO",
      createdAt: past,
      updatedAt: past,
    })
  );
});

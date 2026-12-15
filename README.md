# ANDRAX — Enterprise AI Trading Intelligence Platform

**ANDRAX** is an institutional-grade AI trading intelligence and demo simulation platform built in Kotlin and Jetpack Compose for Android phones, tablets, foldables, and ChromeOS/desktop windows, ready for APK/AAB packaging.

## Architecture Overview

- **Presentation Layer (`com.example.ui`)**: Material Design 3 adaptive UI (`BoxWithConstraints` switching between `NavigationBar` on phones and `NavigationRail` + multi-pane layouts on tablets/desktops), custom `Canvas` interactive candlestick charts, RSI/MACD/ATR sub-panes, and equity curves.
- **ViewModel Layer (`com.example.viewmodel`)**: `AndraxMainViewModel` and `AiEngineViewModel` using `StateFlow`, `WhileSubscribed(5000)`, and two-tier Firestore `CancellationException` unwrapping.
- **Domain Engine (`com.example.domain.engine`)**:
  - `TechnicalAnalysisEngine`: Deterministic computation of EMA (9, 21, 50, 200), SMA (20, 50), Wilder's RSI (14), MACD (12, 26, 9), Bollinger Bands (20, 2.0), ATR (14), Swing Support/Resistance clustering, and Candlestick Pattern recognition.
  - `PositionCalculator`: Exness-aligned lot sizing, margin requirement, pip value, and Raw Spread / Standard commission modeling.
  - `BacktestEngine`: Walk-forward historical strategy backtester over real market candles.
- **Live Market Data (`com.example.data.network`)**:
  - `MarketRepository`: Real OHLCV candles and spot rates from Yahoo Finance v8 Chart API, Kraken Public Spot API (crypto fallback), ECB Frankfurter API (forex fallback), and ForexFactory/FairEconomy live economic calendar. **Zero fabricated market data.**
- **Cloud & AI (`com.example.data.firebase`)**:
  - **Firebase AI Logic (`GeminiAiRepository`)**: `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`), structured JSON schema output (`Schema.obj`), and streaming analyst chat.
  - **Cloud Firestore (`AndraxFirestoreRepository`)**: User-scoped subcollections (`/users/{uid}/...`) with zero-trust `firestore.rules`, server timestamps (`FieldValue.serverTimestamp()`), and Google Sign-In via Jetpack `CredentialManager`.

## Security & Environment Isolation

- **DEMO Environment**: Uses isolated virtual USD funds (`demo_positions` strictly gated to `environmentTag == "DEMO"` in `firestore.rules`), spread/commission modeling, and simulated SL/TP execution.
- **REAL Environment (Strictly Read-Only)**: Disables order placement and simulation controls. ANDRAX never executes real-money orders or collects brokerage passwords.
- **Hardware-Backed Vault (`SecureVault`)**: Encrypts optional local Exness Demo read-only bridge metadata using Android Keystore `AES/GCM/NoPadding`.
- **Firebase App Check**: Configured in `MainActivity.onCreate()` before UI or ViewModels (`DebugAppCheckProviderFactory` in debug, `RecaptchaAppCheckProviderFactory` in release).

## Build & Verification

- Compile Kotlin & Android APK: `./gradlew :app:assembleDebug`
- Run Unit & Robolectric Tests: `./gradlew :app:testDebugUnitTest`
- Run Firestore Security Rules Tests: `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`

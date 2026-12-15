package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.EnvironmentMode
import com.example.domain.model.ExnessAccountType
import com.example.domain.model.UserPreferences
import com.example.ui.theme.AmberDeepSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import java.util.Locale

@Composable
fun AndraxTopCommandBar(
    environmentMode: EnvironmentMode,
    demoBalanceUsd: Double,
    onToggleEnvironment: () -> Unit,
    onRefreshMarket: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = DeepCarbon,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.andrax_cobra_icon_1797348247758),
                        contentDescription = "ANDRAX Cobra Logo",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.dp, LuminousEmerald, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text(
                            text = "ANDRAX",
                            style = MaterialTheme.typography.titleLarge,
                            color = MetallicSilver
                        )
                        Text(
                            text = if (environmentMode == EnvironmentMode.DEMO) {
                                "Virtual: $${String.format(Locale.US, "%,.2f", demoBalanceUsd)}"
                            } else {
                                "Read-Only Intelligence"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = BrushedSilver
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isDemo = environmentMode == EnvironmentMode.DEMO
                    Surface(
                        color = if (isDemo) EmeraldMutedSurface else AmberDeepSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isDemo) LuminousEmerald else AmberWarning
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleEnvironment)
                            .testTag("environment_toggle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!isDemo) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Read Only",
                                    tint = AmberWarning,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (isDemo) stringResource(R.string.env_demo_label) else stringResource(R.string.env_real_readonly_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDemo) LuminousEmerald else AmberWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshMarket,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Live Market Feed",
                            tint = MetallicSilver
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Exness & Security Settings",
                            tint = MetallicSilver
                        )
                    }
                }
            }
            HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
        }
    }
}

@Composable
fun RealReadOnlyWarningCard(
    onSwitchToDemo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AmberDeepSurface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarning.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = "Read-Only Security Guard",
                tint = AmberWarning,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REAL ENVIRONMENT • READ-ONLY",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarning
                )
                Text(
                    text = stringResource(R.string.real_readonly_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MetallicSilver
                )
            }
            if (onSwitchToDemo != null) {
                TextButton(onClick = onSwitchToDemo) {
                    Text("Use DEMO", color = LuminousEmerald)
                }
            }
        }
    }
}

@Composable
fun EnvironmentAndExnessDialog(
    preferences: UserPreferences,
    userEmail: String,
    exnessDemoServer: String,
    exnessDemoTokenConfigured: Boolean,
    onDismiss: () -> Unit,
    onSelectEnvironment: (EnvironmentMode) -> Unit,
    onSaveDemoSettings: (Long, ExnessAccountType, Double, Double, Boolean) -> Unit,
    onResetDemoBalance: () -> Unit,
    onSaveVaultBridge: (String, String) -> Unit,
    onClearVaultBridge: () -> Unit,
    onSignOut: () -> Unit
) {
    var envMode by remember(preferences) { mutableStateOf(EnvironmentMode.fromRaw(preferences.environmentMode)) }
    var leverage by remember(preferences) { mutableStateOf(preferences.demoLeverage) }
    var acctType by remember(preferences) { mutableStateOf(ExnessAccountType.fromRaw(preferences.exnessAccountType)) }
    var notificationsEnabled by remember(preferences) { mutableStateOf(preferences.notificationsEnabled) }
    var serverInput by remember(exnessDemoServer) { mutableStateOf(exnessDemoServer) }
    var tokenInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteSurface,
        titleContentColor = MetallicSilver,
        textContentColor = BrushedSilver,
        title = {
            Text("Exness Environment & Security", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Signed in: $userEmail", style = MaterialTheme.typography.bodySmall, color = LuminousEmerald)

                Text("Environment Mode", style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = envMode == EnvironmentMode.DEMO,
                        onClick = {
                            envMode = EnvironmentMode.DEMO
                            onSelectEnvironment(EnvironmentMode.DEMO)
                        },
                        label = { Text("DEMO (Simulated)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldMutedSurface,
                            selectedLabelColor = LuminousEmerald
                        )
                    )
                    FilterChip(
                        selected = envMode == EnvironmentMode.REAL_READ_ONLY,
                        onClick = {
                            envMode = EnvironmentMode.REAL_READ_ONLY
                            onSelectEnvironment(EnvironmentMode.REAL_READ_ONLY)
                        },
                        label = { Text("REAL (Read-Only)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberDeepSurface,
                            selectedLabelColor = AmberWarning
                        )
                    )
                }

                HorizontalDivider(color = HairlineBorder)
                Text("Exness Demo Account Modeling", style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExnessAccountType.entries.forEach { type ->
                        FilterChip(
                            selected = acctType == type,
                            onClick = { acctType = type },
                            label = { Text(if (type == ExnessAccountType.RAW_SPREAD) "Raw Spread" else "Standard") }
                        )
                    }
                }

                Text("Demo Leverage", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50L, 100L, 200L, 500L).forEach { lev ->
                        FilterChip(
                            selected = leverage == lev,
                            onClick = { leverage = lev },
                            label = { Text("1:$lev") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Push Alerts & SL/TP Triggers", style = MaterialTheme.typography.bodyMedium, color = MetallicSilver)
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveDemoSettings(
                                leverage,
                                acctType,
                                preferences.maxDailyLossPct,
                                preferences.maxRiskPerTradePct,
                                notificationsEnabled
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply Config")
                    }
                    OutlinedButton(
                        onClick = onResetDemoBalance,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset $10k", color = MetallicSilver)
                    }
                }

                HorizontalDivider(color = HairlineBorder)
                Text("Authorized Demo Bridge (Keystore Encrypted)", style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                Text(
                    "Optional read-only Exness Demo server/token stored locally using AES-256-GCM. Never enter brokerage passwords.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrushedSilver
                )
                OutlinedTextField(
                    value = serverInput,
                    onValueChange = { serverInput = it },
                    label = { Text("Exness Demo Server (e.g. Exness-MT5Trial7)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = {
                        Text(if (exnessDemoTokenConfigured) "Read-Only Demo Token (Configured)" else "Read-Only Demo Token (Optional)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSaveVaultBridge(serverInput, tokenInput)
                            tokenInput = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Encrypt & Save", color = LuminousEmerald)
                    }
                    if (exnessDemoTokenConfigured || exnessDemoServer.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                serverInput = ""
                                tokenInput = ""
                                onClearVaultBridge()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Wipe Vault", color = BearishCrimson)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = LuminousEmerald)
            }
        },
        dismissButton = {
            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = BearishCrimson)
            }
        }
    )
}

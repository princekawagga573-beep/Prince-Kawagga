package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.EconomicImpact
import com.example.domain.model.PriceAlert
import com.example.ui.theme.AmberDeepSurface
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BearishDeepSurface
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.AccountMetrics
import com.example.viewmodel.CalendarLoadState
import com.example.viewmodel.MainDashboardUiState
import java.util.Locale
import kotlin.math.abs

@Composable
fun RiskMacroScreen(
    state: MainDashboardUiState,
    metrics: AccountMetrics,
    onRefreshCalendar: () -> Unit,
    onCreateAlert: (symbol: String, condition: String, threshold: Double) -> Unit,
    onToggleAlert: (PriceAlert) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    val context = LocalContext.current
    var impactFilter by remember { mutableStateOf("ALL") }
    var showAlertDialog by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Portfolio Risk Monitor
        val drawdownPct = if (metrics.balanceUsd > 0.0 && metrics.unrealizedPnlUsd < 0.0) {
            (abs(metrics.unrealizedPnlUsd) / metrics.balanceUsd) * 100.0
        } else 0.0
        val marginUtilization = if (metrics.equityUsd > 0.0) {
            (metrics.usedMarginUsd / metrics.equityUsd) * 100.0
        } else 0.0
        val maxDd = state.preferences.maxDailyLossPct
        val breachRisk = drawdownPct >= maxDd

        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, if (breachRisk) BearishCrimson else HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("RISK MONITORING & EXPOSURE GUARD", style = MaterialTheme.typography.titleMedium, color = MetallicSilver)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Floating Drawdown vs Limit", style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
                    Text(
                        String.format(Locale.US, "%.2f%% / %.1f%%", drawdownPct, maxDd),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (breachRisk) BearishCrimson else LuminousEmerald
                    )
                }
                LinearProgressIndicator(
                    progress = { (drawdownPct / maxDd.coerceAtLeast(0.5)).toFloat().coerceIn(0f, 1f) },
                    color = if (breachRisk) BearishCrimson else LuminousEmerald,
                    trackColor = DeepCarbon,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Margin Utilization", style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
                    Text(
                        String.format(Locale.US, "%.1f%% ($%,.2f used)", marginUtilization, metrics.usedMarginUsd),
                        style = MaterialTheme.typography.labelMedium,
                        color = MetallicSilver
                    )
                }
                LinearProgressIndicator(
                    progress = { (marginUtilization / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = if (marginUtilization > 60.0) AmberWarning else InfoCyan,
                    trackColor = DeepCarbon,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
            }
        }

        // 2. Price & Indicator Alerts + Android Notification Permission
        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("MARKET ALERTS (${state.alerts.size})", style = MaterialTheme.typography.titleMedium, color = MetallicSilver)
                    Button(
                        onClick = { showAlertDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                        modifier = Modifier.testTag("create_alert_button")
                    ) {
                        Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("New Alert")
                    }
                }

                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AmberWarning)
                        Text(" Enable Push Notifications for Alerts", color = AmberWarning)
                    }
                }

                if (state.alerts.isEmpty()) {
                    Text(
                        "Create price or RSI alerts to receive real-time triggers when live feeds cross your levels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrushedSilver
                    )
                } else {
                    state.alerts.forEach { alert ->
                        Surface(
                            color = DeepCarbon,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${alert.symbol} • ${alert.condition} ${alert.threshold}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (alert.triggered) AmberWarning else MetallicSilver
                                    )
                                    alert.lastMessage?.let { msg ->
                                        Text(msg, style = MaterialTheme.typography.bodySmall, color = LuminousEmerald)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = alert.active,
                                        onCheckedChange = { onToggleAlert(alert) }
                                    )
                                    IconButton(onClick = { onDeleteAlert(alert.id) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Alert", tint = BrushedSilver)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. In-App Notification Log
        if (state.notifications.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
                border = BorderStroke(1.dp, HairlineBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("RECENT NOTIFICATIONS", style = MaterialTheme.typography.labelMedium, color = BrushedSilver)
                    state.notifications.take(6).forEach { notif ->
                        Surface(
                            color = DeepCarbon,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${notif.title} • ${notif.symbol}", style = MaterialTheme.typography.labelMedium, color = LuminousEmerald)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MetallicSilver)
                            }
                        }
                    }
                }
            }
        }

        // 4. Live Economic Calendar
        Card(
            colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
            border = BorderStroke(1.dp, HairlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LIVE ECONOMIC CALENDAR", style = MaterialTheme.typography.titleMedium, color = MetallicSilver)
                    IconButton(onClick = onRefreshCalendar, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Calendar", tint = MetallicSilver)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "HIGH", "MEDIUM").forEach { lvl ->
                        FilterChip(
                            selected = impactFilter == lvl,
                            onClick = { impactFilter = lvl },
                            label = { Text(lvl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldMutedSurface,
                                selectedLabelColor = LuminousEmerald
                            )
                        )
                    }
                }

                when (val cal = state.calendarState) {
                    is CalendarLoadState.Loading -> {
                        CircularProgressIndicator(color = LuminousEmerald, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    is CalendarLoadState.Error -> {
                        Surface(
                            color = BearishDeepSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(cal.message, style = MaterialTheme.typography.bodySmall, color = BearishCrimson)
                                TextButton(onClick = onRefreshCalendar) {
                                    Text("Retry Calendar Feed", color = LuminousEmerald)
                                }
                            }
                        }
                    }
                    is CalendarLoadState.Ready -> {
                        val events = cal.events.filter {
                            impactFilter == "ALL" || it.impact.name == impactFilter
                        }.take(25)
                        if (events.isEmpty()) {
                            Text("No scheduled releases for selected impact filter.", style = MaterialTheme.typography.bodySmall, color = BrushedSilver)
                        } else {
                            events.forEach { ev ->
                                val (bg, fg) = when (ev.impact) {
                                    EconomicImpact.HIGH -> BearishDeepSurface to BearishCrimson
                                    EconomicImpact.MEDIUM -> AmberDeepSurface to AmberWarning
                                    EconomicImpact.LOW -> DeepCarbon to BrushedSilver
                                }
                                Surface(
                                    color = DeepCarbon,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ev.country} • ${ev.title}", style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                                            Text(
                                                "Fcst: ${ev.forecast} | Prev: ${ev.previous} • ${ev.dateIso.take(16).replace('T', ' ')}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrushedSilver
                                            )
                                        }
                                        Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                ev.impact.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAlertDialog) {
        var condition by remember { mutableStateOf("PRICE_ABOVE") }
        var thresholdInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAlertDialog = false },
            containerColor = GraphiteSurface,
            title = { Text("Arm Alert • ${state.selectedInstrument.symbol}", color = MetallicSilver) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PRICE_ABOVE", "PRICE_BELOW").forEach { c ->
                            FilterChip(
                                selected = condition == c,
                                onClick = { condition = c },
                                label = { Text(if (c == "PRICE_ABOVE") "Price >=" else "Price <=") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("RSI_OVERBOUGHT", "RSI_OVERSOLD").forEach { c ->
                            FilterChip(
                                selected = condition == c,
                                onClick = {
                                    condition = c
                                    thresholdInput = if (c == "RSI_OVERBOUGHT") "70" else "30"
                                },
                                label = { Text(if (c == "RSI_OVERBOUGHT") "RSI >=" else "RSI <=") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = thresholdInput,
                        onValueChange = { thresholdInput = it },
                        label = { Text("Threshold Value") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        thresholdInput.toDoubleOrNull()?.let { v ->
                            onCreateAlert(state.selectedInstrument.symbol, condition, v)
                            showAlertDialog = false
                        }
                    },
                    enabled = thresholdInput.toDoubleOrNull() != null,
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack)
                ) {
                    Text("Arm Alert")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAlertDialog = false }) {
                    Text("Cancel", color = BrushedSilver)
                }
            }
        )
    }
}

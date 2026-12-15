package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.InstrumentCatalog
import com.example.domain.model.JournalEntry
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InfoCyan
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.MainDashboardUiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun JournalScreen(
    state: MainDashboardUiState,
    onAddEntry: (
        symbol: String,
        direction: String,
        setupTag: String,
        notes: String,
        emotion: String,
        disciplineScore: Int,
        pnlUsd: Double?
    ) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    var filterDirection by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = state.journalEntries.filter { entry ->
        (filterDirection == "ALL" || entry.direction == filterDirection) &&
            (searchQuery.isBlank() ||
                entry.symbol.contains(searchQuery, ignoreCase = true) ||
                entry.setupTag.contains(searchQuery, ignoreCase = true) ||
                entry.notes.contains(searchQuery, ignoreCase = true))
    }

    val avgDiscipline = if (state.journalEntries.isNotEmpty()) {
        state.journalEntries.map { it.disciplineScore }.average()
    } else 0.0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary & Add Header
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
                    Column {
                        Text("TRADING JOURNAL", style = MaterialTheme.typography.titleLarge, color = MetallicSilver)
                        Text(
                            "${state.journalEntries.size} Entries • Avg Discipline: ${String.format(Locale.US, "%.1f/10", avgDiscipline)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuminousEmerald
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("add_journal_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Log Trade", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search symbol, setup tag, or thesis...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "LONG", "SHORT", "OBSERVATION").forEach { dir ->
                        FilterChip(
                            selected = filterDirection == dir,
                            onClick = { filterDirection = dir },
                            label = { Text(dir) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldMutedSurface,
                                selectedLabelColor = LuminousEmerald
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = DeepCarbon,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No journal entries match your filter. Tap 'Log Trade' to record setups, psychology, and execution review.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrushedSilver,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            filtered.forEach { entry ->
                JournalEntryCard(entry = entry, onDelete = { onDeleteEntry(entry.id) })
            }
        }
    }

    if (showCreateDialog) {
        CreateJournalDialog(
            defaultSymbol = state.selectedInstrument.symbol,
            onDismiss = { showCreateDialog = false },
            onSave = { sym, dir, setup, notes, emo, disc, pnl ->
                onAddEntry(sym, dir, setup, notes, emo, disc, pnl)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun JournalEntryCard(
    entry: JournalEntry,
    onDelete: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }
    val dirColor = when (entry.direction) {
        "LONG" -> LuminousEmerald
        "SHORT" -> BearishCrimson
        else -> InfoCyan
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        border = BorderStroke(1.dp, HairlineBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.symbol, style = MaterialTheme.typography.titleMedium, color = MetallicSilver)
                    Surface(
                        color = DeepCarbon,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, dirColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            entry.direction,
                            style = MaterialTheme.typography.labelSmall,
                            color = dirColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(entry.environmentTag, style = MaterialTheme.typography.labelSmall, color = BrushedSilver)
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Journal Entry", tint = BrushedSilver)
                }
            }

            Text(
                "Setup: ${entry.setupTag}  •  Emotion: ${entry.emotion}  •  Discipline: ${entry.disciplineScore}/10",
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarning
            )
            Text(entry.notes, style = MaterialTheme.typography.bodyMedium, color = MetallicSilver)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrushedSilver
                )
                entry.pnlUsd?.let { pnl ->
                    Text(
                        text = String.format(Locale.US, "P&L: %+$%.2f", pnl),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pnl >= 0) LuminousEmerald else BearishCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateJournalDialog(
    defaultSymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Int, Double?) -> Unit
) {
    var symbol by remember { mutableStateOf(defaultSymbol) }
    var direction by remember { mutableStateOf("LONG") }
    var setupTag by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var emotion by remember { mutableStateOf("DISCIPLINED") }
    var discipline by remember { mutableFloatStateOf(8f) }
    var pnlText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GraphiteSurface,
        title = { Text("New Trading Journal Entry", color = MetallicSilver) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(InstrumentCatalog.defaults) { inst ->
                        FilterChip(
                            selected = symbol == inst.symbol,
                            onClick = { symbol = inst.symbol },
                            label = { Text(inst.symbol) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LONG", "SHORT", "OBSERVATION").forEach { d ->
                        FilterChip(
                            selected = direction == d,
                            onClick = { direction = d },
                            label = { Text(d) }
                        )
                    }
                }
                OutlinedTextField(
                    value = setupTag,
                    onValueChange = { setupTag = it },
                    label = { Text("Setup Tag (e.g. EMA Pullback)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_setup_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Execution Notes & Market Context") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_notes_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("DISCIPLINED", "CONFIDENT", "CAUTIOUS", "FOMO", "FEARFUL")) { emo ->
                        FilterChip(
                            selected = emotion == emo,
                            onClick = { emotion = emo },
                            label = { Text(emo) }
                        )
                    }
                }
                Text("Discipline Score: ${discipline.toInt()}/10", style = MaterialTheme.typography.labelMedium, color = LuminousEmerald)
                Slider(
                    value = discipline,
                    onValueChange = { discipline = it },
                    valueRange = 1f..10f,
                    steps = 8
                )
                OutlinedTextField(
                    value = pnlText,
                    onValueChange = { pnlText = it },
                    label = { Text("Outcome P&L USD (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (setupTag.isNotBlank() && notes.isNotBlank()) {
                        onSave(symbol, direction, setupTag, notes, emotion, discipline.toInt(), pnlText.toDoubleOrNull())
                    }
                },
                enabled = setupTag.isNotBlank() && notes.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = LuminousEmerald, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("journal_save_button")
            ) {
                Text("Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BrushedSilver)
            }
        }
    )
}

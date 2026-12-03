package io.github.bomzheg.nqc.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.bomzheg.nqc.data.HostInput
import io.github.bomzheg.nqc.data.Settings
import io.github.bomzheg.nqc.net.CheckResult
import io.github.bomzheg.nqc.net.Status
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String = "",
    confirmText: String = "Save",
    validate: (String) -> String? = { if (it.isBlank()) "Must not be empty" else null },
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val error = validate(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                isError = error != null && text.isNotEmpty(),
                supportingText = { if (error != null && text.isNotEmpty()) Text(error) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = error == null) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AddHostsDialog(groupName: String, onDismiss: () -> Unit, onConfirm: (List<String>) -> Unit) {
    var text by remember { mutableStateOf("") }
    val parsed = HostInput.parseMany(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to \"$groupName\"") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("IP addresses or domains") },
                    placeholder = { Text("8.8.8.8\nexample.com") },
                    minLines = 3,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "One or more, separated by new lines, spaces or commas. URLs are accepted.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (parsed.invalid.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Invalid: ${parsed.invalid.joinToString(", ")}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(parsed.valid) },
                enabled = parsed.valid.isNotEmpty() && parsed.invalid.isEmpty(),
            ) { Text(if (parsed.valid.size > 1) "Add ${parsed.valid.size}" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, message: String, confirmText: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmText, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DetailsDialog(
    host: String,
    status: Status,
    result: CheckResult,
    onDismiss: () -> Unit,
    onRecheck: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var showRaw by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(host, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(status)
                    Text(result.summary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        text = {
            SelectionContainer {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (status) {
                        Status.DISABLED -> Text("This entry (or its group) is disabled and is not checked.")
                        Status.UNKNOWN -> Text("Not checked yet. Tap \"Check\" to run a check.")
                        Status.RUNNING -> Text("Check in progress…")
                        else -> {
                            if (result.checkedAt > 0) {
                                DetailRow("Checked at", DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(result.checkedAt)))
                            }
                            result.details.forEach { (k, v) -> DetailRow(k, v) }
                            if (result.rawOutput != null) {
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { showRaw = !showRaw }) {
                                    Text(if (showRaw) "Hide raw output" else "Show raw output")
                                }
                                if (showRaw) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            result.rawOutput.trimEnd(),
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodySmall,
                                            softWrap = false,
                                            modifier = Modifier
                                                .horizontalScroll(rememberScrollState())
                                                .padding(8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (onRecheck != null) TextButton(onClick = onRecheck) { Text("Check") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onEdit) { Text("Edit") }
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
    HorizontalDivider()
}

private val AUTO_REFRESH_OPTIONS = listOf(0 to "Off", 30 to "30 s", 60 to "1 min", 300 to "5 min", 900 to "15 min")

@Composable
fun SettingsDialog(settings: Settings, onDismiss: () -> Unit, onSave: (Settings) -> Unit) {
    var count by remember { mutableFloatStateOf(settings.pingCount.toFloat()) }
    var timeout by remember { mutableFloatStateOf(settings.timeoutSec.toFloat()) }
    var warn by remember { mutableStateOf(settings.warnLatencyMs.toString()) }
    var auto by remember { mutableStateOf(settings.autoRefreshSec) }
    val warnValue = warn.toIntOrNull()?.takeIf { it in 1..60_000 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Pings per check: ${count.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(value = count, onValueChange = { count = it }, valueRange = 1f..10f, steps = 8)
                Text("Reply timeout: ${timeout.roundToInt()} s", style = MaterialTheme.typography.labelLarge)
                Slider(value = timeout, onValueChange = { timeout = it }, valueRange = 1f..10f, steps = 8)
                OutlinedTextField(
                    value = warn,
                    onValueChange = { warn = it.filter(Char::isDigit).take(5) },
                    label = { Text("Warn when avg latency above, ms") },
                    singleLine = true,
                    isError = warnValue == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Auto re-check (while app is open)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    AUTO_REFRESH_OPTIONS.forEach { (sec, label) ->
                        FilterChip(
                            selected = auto == sec,
                            onClick = { auto = sec },
                            label = { Text(label) },
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = warnValue != null,
                onClick = {
                    onSave(
                        settings.copy(
                            pingCount = count.roundToInt(),
                            timeoutSec = timeout.roundToInt(),
                            warnLatencyMs = warnValue ?: settings.warnLatencyMs,
                            autoRefreshSec = auto,
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

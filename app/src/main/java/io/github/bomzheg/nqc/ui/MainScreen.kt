package io.github.bomzheg.nqc.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.bomzheg.nqc.data.HostInput
import io.github.bomzheg.nqc.data.Target
import io.github.bomzheg.nqc.data.TargetGroup
import io.github.bomzheg.nqc.net.CheckResult
import io.github.bomzheg.nqc.net.Status
import io.github.bomzheg.nqc.net.aggregate
import kotlinx.coroutines.delay

/** Dialogs that can be open on the main screen. */
private sealed interface UiDialog {
    data object AddGroup : UiDialog
    data object Settings : UiDialog
    data class RenameGroup(val group: TargetGroup) : UiDialog
    data class DeleteGroup(val group: TargetGroup) : UiDialog
    data class AddHosts(val group: TargetGroup) : UiDialog
    data class Details(val targetId: String) : UiDialog
    data class EditTarget(val target: Target) : UiDialog
    data class DeleteTarget(val target: Target) : UiDialog
}

private fun statusOf(group: TargetGroup, target: Target, results: Map<String, CheckResult>): Status =
    if (!group.enabled || !target.enabled) Status.DISABLED else results[target.id]?.status ?: Status.UNKNOWN

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<UiDialog?>(null) }

    // Periodic auto re-check, only while the app is visible.
    val lifecycleOwner = LocalLifecycleOwner.current
    val autoSec = state.settings.autoRefreshSec
    LaunchedEffect(autoSec, lifecycleOwner) {
        if (autoSec > 0) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(autoSec * 1000L)
                    vm.checkAll()
                }
            }
        }
    }

    val allStatuses = state.groups.flatMap { g -> g.targets.map { statusOf(g, it, results) } }
    val anyRunning = Status.RUNNING in allStatuses
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(anyRunning) { if (!anyRunning) pulled = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Net Checker")
                        Text(
                            overallSummary(allStatuses),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = vm::checkAll, enabled = !anyRunning) {
                        Icon(Icons.Default.Refresh, contentDescription = "Check all")
                    }
                    IconButton(onClick = { dialog = UiDialog.Settings }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { dialog = UiDialog.AddGroup },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Group") },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = pulled && anyRunning,
            onRefresh = { pulled = true; vm.checkAll() },
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (state.groups.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No groups yet.\nTap \"Group\" to create one, then add IPs or domains to it.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(state.groups, key = { _, g -> g.id }) { index, group ->
                        GroupCard(
                            group = group,
                            results = results,
                            canMoveUp = index > 0,
                            canMoveDown = index < state.groups.lastIndex,
                            onToggleExpanded = { vm.toggleExpanded(group.id) },
                            onEnabledChange = { vm.setGroupEnabled(group.id, it) },
                            onCheck = { vm.checkGroup(group.id) },
                            onAddHosts = { dialog = UiDialog.AddHosts(group) },
                            onRename = { dialog = UiDialog.RenameGroup(group) },
                            onDelete = { dialog = UiDialog.DeleteGroup(group) },
                            onMove = { vm.moveGroup(group.id, it) },
                            onTargetClick = { dialog = UiDialog.Details(it.id) },
                            onTargetEnabledChange = { t, enabled -> vm.setTargetEnabled(t.id, enabled) },
                        )
                    }
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        UiDialog.AddGroup -> TextInputDialog(
            title = "New group",
            label = "Group name",
            confirmText = "Create",
            onDismiss = { dialog = null },
            onConfirm = { vm.addGroup(it); dialog = null },
        )
        UiDialog.Settings -> SettingsDialog(
            settings = state.settings,
            onDismiss = { dialog = null },
            onSave = { vm.updateSettings(it); dialog = null },
        )
        is UiDialog.RenameGroup -> TextInputDialog(
            title = "Rename group",
            label = "Group name",
            initial = d.group.name,
            onDismiss = { dialog = null },
            onConfirm = { vm.renameGroup(d.group.id, it); dialog = null },
        )
        is UiDialog.DeleteGroup -> ConfirmDialog(
            title = "Delete group?",
            message = "\"${d.group.name}\" and its ${d.group.targets.size} entries will be removed.",
            confirmText = "Delete",
            onDismiss = { dialog = null },
            onConfirm = { vm.deleteGroup(d.group.id); dialog = null },
        )
        is UiDialog.AddHosts -> AddHostsDialog(
            groupName = d.group.name,
            onDismiss = { dialog = null },
            onConfirm = { vm.addTargets(d.group.id, it); dialog = null },
        )
        is UiDialog.Details -> {
            val pair = state.groups.firstNotNullOfOrNull { g -> g.targets.find { it.id == d.targetId }?.let { g to it } }
            if (pair == null) {
                LaunchedEffect(d) { dialog = null }
            } else {
                val (group, target) = pair
                val status = statusOf(group, target, results)
                DetailsDialog(
                    host = target.host,
                    status = status,
                    result = results[target.id] ?: CheckResult.Unknown,
                    onDismiss = { dialog = null },
                    onRecheck = if (status != Status.DISABLED && status != Status.RUNNING) {
                        { vm.checkTarget(target.id) }
                    } else {
                        null
                    },
                    onEdit = { dialog = UiDialog.EditTarget(target) },
                    onDelete = { dialog = UiDialog.DeleteTarget(target) },
                )
            }
        }
        is UiDialog.EditTarget -> TextInputDialog(
            title = "Edit entry",
            label = "IP address or domain",
            initial = d.target.host,
            validate = { if (HostInput.isValid(HostInput.normalize(it))) null else "Not a valid IP or domain" },
            onDismiss = { dialog = null },
            onConfirm = { vm.editTarget(d.target.id, HostInput.normalize(it)); dialog = UiDialog.Details(d.target.id) },
        )
        is UiDialog.DeleteTarget -> ConfirmDialog(
            title = "Delete entry?",
            message = "\"${d.target.host}\" will be removed.",
            confirmText = "Delete",
            onDismiss = { dialog = null },
            onConfirm = { vm.deleteTarget(d.target.id); dialog = null },
        )
    }
}

private fun overallSummary(statuses: List<Status>): String {
    if (statuses.isEmpty()) return "Nothing to check"
    val parts = buildList {
        statuses.count { it == Status.OK }.takeIf { it > 0 }?.let { add("$it ok") }
        statuses.count { it == Status.WARNING }.takeIf { it > 0 }?.let { add("$it warn") }
        statuses.count { it == Status.ERROR }.takeIf { it > 0 }?.let { add("$it error") }
        statuses.count { it == Status.RUNNING }.takeIf { it > 0 }?.let { add("$it checking") }
        statuses.count { it == Status.DISABLED }.takeIf { it > 0 }?.let { add("$it off") }
    }
    return parts.joinToString(" · ").ifEmpty { "Not checked" }
}

@Composable
private fun GroupCard(
    group: TargetGroup,
    results: Map<String, CheckResult>,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleExpanded: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onAddHosts: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
    onTargetClick: (Target) -> Unit,
    onTargetEnabledChange: (Target, Boolean) -> Unit,
) {
    val statuses = group.targets.map { statusOf(group, it, results) }
    val groupStatus = if (!group.enabled) Status.DISABLED else aggregate(statuses.filter { it != Status.DISABLED })
    val active = statuses.filter { it != Status.DISABLED }
    var menu by remember { mutableStateOf(false) }

    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Icon(
                if (group.expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (group.expanded) "Collapse" else "Expand",
            )
            Spacer(Modifier.width(4.dp))
            StatusDot(groupStatus, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).alpha(if (group.enabled) 1f else 0.5f)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        !group.enabled -> "Disabled · ${group.targets.size} entries"
                        group.targets.isEmpty() -> "Empty"
                        else -> "${active.count { it == Status.OK }}/${active.size} ok" +
                            (if (active.size < statuses.size) " · ${statuses.size - active.size} off" else "")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onCheck, enabled = group.enabled && groupStatus != Status.RUNNING) {
                Icon(Icons.Default.Refresh, contentDescription = "Check group")
            }
            Switch(checked = group.enabled, onCheckedChange = onEnabledChange)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Group menu") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Add IP / domain") },
                        leadingIcon = { Icon(Icons.Default.Add, null) },
                        onClick = { menu = false; onAddHosts() },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menu = false; onRename() },
                    )
                    if (canMoveUp) {
                        DropdownMenuItem(
                            text = { Text("Move up") },
                            leadingIcon = { Icon(Icons.Default.ArrowUpward, null) },
                            onClick = { menu = false; onMove(-1) },
                        )
                    }
                    if (canMoveDown) {
                        DropdownMenuItem(
                            text = { Text("Move down") },
                            leadingIcon = { Icon(Icons.Default.ArrowDownward, null) },
                            onClick = { menu = false; onMove(1) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }

        AnimatedVisibility(visible = group.expanded) {
            Column {
                group.targets.forEach { target ->
                    HorizontalDivider()
                    TargetRow(
                        target = target,
                        groupEnabled = group.enabled,
                        status = statusOf(group, target, results),
                        result = results[target.id],
                        onClick = { onTargetClick(target) },
                        onEnabledChange = { onTargetEnabledChange(target, it) },
                    )
                }
                HorizontalDivider()
                TextButton(onClick = onAddHosts, modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add IP / domain")
                }
            }
        }
    }
}

@Composable
private fun TargetRow(
    target: Target,
    groupEnabled: Boolean,
    status: Status,
    result: CheckResult?,
    onClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    val summary = when (status) {
        Status.DISABLED -> if (!target.enabled) "Disabled" else "Group disabled"
        else -> result?.summary ?: CheckResult.Unknown.summary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
    ) {
        StatusDot(status)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).alpha(if (status == Status.DISABLED) 0.5f else 1f)) {
            Text(
                target.host,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = when (status) {
                    Status.ERROR, Status.WARNING, Status.OK -> status.color()
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = target.enabled,
            onCheckedChange = onEnabledChange,
            modifier = Modifier.alpha(if (groupEnabled) 1f else 0.6f),
        )
    }
}

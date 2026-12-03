package io.github.bomzheg.nqc.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bomzheg.nqc.data.AppState
import io.github.bomzheg.nqc.data.Repository
import io.github.bomzheg.nqc.data.Settings
import io.github.bomzheg.nqc.data.Target
import io.github.bomzheg.nqc.data.TargetGroup
import io.github.bomzheg.nqc.net.CheckResult
import io.github.bomzheg.nqc.net.Pinger
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repository(app)
    private val pinger = Pinger()
    private val semaphore = Semaphore(MAX_PARALLEL)
    private val jobs = mutableMapOf<String, Job>()

    val state: StateFlow<AppState> = repo.state

    private val _results = MutableStateFlow<Map<String, CheckResult>>(emptyMap())
    val results: StateFlow<Map<String, CheckResult>> = _results.asStateFlow()

    init {
        checkAll()
    }

    // ---- checks ----

    fun checkAll() {
        state.value.groups.filter { it.enabled }.forEach { g -> checkGroup(g.id) }
    }

    fun checkGroup(groupId: String) {
        val group = state.value.groups.find { it.id == groupId } ?: return
        if (!group.enabled) return
        group.targets.filter { it.enabled }.forEach { check(it) }
    }

    fun checkTarget(targetId: String) {
        val (group, target) = find(targetId) ?: return
        if (group.enabled && target.enabled) check(target)
    }

    private fun check(target: Target) {
        if (jobs[target.id]?.isActive == true) return
        _results.update { it + (target.id to CheckResult.Running) }
        jobs[target.id] = viewModelScope.launch {
            val result = semaphore.withPermit { pinger.check(target.host, state.value.settings) }
            // Drop result if the target was disabled/removed/changed meanwhile.
            val current = find(target.id)
            if (current != null && current.second.host == target.host && current.first.enabled && current.second.enabled) {
                _results.update { it + (target.id to result) }
            } else {
                _results.update { it - target.id }
            }
        }
    }

    private fun cancel(targetIds: Collection<String>) {
        targetIds.forEach { jobs.remove(it)?.cancel() }
        _results.update { it - targetIds.toSet() }
    }

    private fun find(targetId: String): Pair<TargetGroup, Target>? {
        for (g in state.value.groups) g.targets.find { it.id == targetId }?.let { return g to it }
        return null
    }

    // ---- groups ----

    fun addGroup(name: String) = mutate { s ->
        s.copy(groups = s.groups + TargetGroup(name = name.trim()))
    }

    fun renameGroup(groupId: String, name: String) = mutateGroup(groupId) { it.copy(name = name.trim()) }

    fun deleteGroup(groupId: String) {
        state.value.groups.find { it.id == groupId }?.let { g -> cancel(g.targets.map { it.id }) }
        mutate { s -> s.copy(groups = s.groups.filterNot { it.id == groupId }) }
    }

    fun setGroupEnabled(groupId: String, enabled: Boolean) {
        mutateGroup(groupId) { it.copy(enabled = enabled) }
        val g = state.value.groups.find { it.id == groupId } ?: return
        if (enabled) checkGroup(groupId) else cancel(g.targets.map { it.id })
    }

    fun toggleExpanded(groupId: String) = mutateGroup(groupId) { it.copy(expanded = !it.expanded) }

    fun moveGroup(groupId: String, delta: Int) = mutate { s ->
        val i = s.groups.indexOfFirst { it.id == groupId }
        val j = i + delta
        if (i < 0 || j !in s.groups.indices) s
        else s.copy(groups = s.groups.toMutableList().apply { add(j, removeAt(i)) })
    }

    // ---- targets ----

    fun addTargets(groupId: String, hosts: List<String>) {
        val newTargets = hosts.map { Target(host = it) }
        mutateGroup(groupId) { g ->
            val existing = g.targets.map { it.host }.toSet()
            g.copy(targets = g.targets + newTargets.filter { it.host !in existing }, expanded = true)
        }
        newTargets.forEach { checkTarget(it.id) }
    }

    fun editTarget(targetId: String, host: String) {
        cancel(listOf(targetId))
        mutateTarget(targetId) { it.copy(host = host) }
        checkTarget(targetId)
    }

    fun deleteTarget(targetId: String) {
        cancel(listOf(targetId))
        mutate { s -> s.copy(groups = s.groups.map { g -> g.copy(targets = g.targets.filterNot { it.id == targetId }) }) }
    }

    fun setTargetEnabled(targetId: String, enabled: Boolean) {
        mutateTarget(targetId) { it.copy(enabled = enabled) }
        if (enabled) checkTarget(targetId) else cancel(listOf(targetId))
    }

    // ---- settings ----

    fun updateSettings(settings: Settings) = mutate { it.copy(settings = settings) }

    // ---- helpers ----

    private fun mutate(transform: (AppState) -> AppState) {
        repo.update(transform)
        viewModelScope.launch { repo.save() }
    }

    private fun mutateGroup(groupId: String, transform: (TargetGroup) -> TargetGroup) = mutate { s ->
        s.copy(groups = s.groups.map { if (it.id == groupId) transform(it) else it })
    }

    private fun mutateTarget(targetId: String, transform: (Target) -> Target) = mutate { s ->
        s.copy(groups = s.groups.map { g -> g.copy(targets = g.targets.map { if (it.id == targetId) transform(it) else it }) })
    }

    companion object {
        private const val MAX_PARALLEL = 8
    }
}

package io.github.bomzheg.nqc.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Stores groups/targets/settings as a single JSON file in the app's private storage. */
class Repository(context: Context) {

    private val file = File(context.filesDir, "state.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private fun load(): AppState = try {
        if (file.exists()) json.decodeFromString(AppState.serializer(), file.readText()) else defaultState()
    } catch (e: Exception) {
        // Keep a copy of an unreadable file instead of silently losing the user's data.
        runCatching { file.copyTo(File(file.parentFile, "state.broken.json"), overwrite = true) }
        AppState()
    }

    private val saveLock = Mutex()

    /** Applies the change to in-memory state immediately (synchronously). Call [save] afterwards. */
    fun update(transform: (AppState) -> AppState) {
        _state.update(transform)
    }

    /** Persists the latest state to disk. */
    suspend fun save() = withContext(Dispatchers.IO) {
        saveLock.withLock {
            val text = json.encodeToString(AppState.serializer(), _state.value)
            val tmp = File(file.parentFile, "state.json.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) {
                file.writeText(text)
                tmp.delete()
            }
        }
    }

    private fun defaultState() = AppState(
        groups = listOf(
            TargetGroup(
                name = "Public DNS",
                targets = listOf(Target(host = "1.1.1.1"), Target(host = "8.8.8.8")),
            ),
            TargetGroup(
                name = "Websites",
                targets = listOf(Target(host = "google.com"), Target(host = "github.com")),
            ),
        ),
    )
}

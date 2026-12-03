package io.github.bomzheg.nqc.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Target(
    val id: String = UUID.randomUUID().toString(),
    /** IP address (v4/v6) or domain name. */
    val host: String,
    val enabled: Boolean = true,
)

@Serializable
data class TargetGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val enabled: Boolean = true,
    val expanded: Boolean = true,
    val targets: List<Target> = emptyList(),
)

@Serializable
data class Settings(
    /** Number of ICMP echo requests per check. */
    val pingCount: Int = 3,
    /** Per-reply timeout, seconds. */
    val timeoutSec: Int = 2,
    /** Average RTT above this is reported as a warning. */
    val warnLatencyMs: Int = 300,
    /** Auto re-check interval while the app is open, seconds; 0 = off. */
    val autoRefreshSec: Int = 0,
)

@Serializable
data class AppState(
    val groups: List<TargetGroup> = emptyList(),
    val settings: Settings = Settings(),
)

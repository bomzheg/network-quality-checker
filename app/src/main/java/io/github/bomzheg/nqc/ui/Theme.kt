package io.github.bomzheg.nqc.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.bomzheg.nqc.net.Status

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

object StatusColors {
    val Ok = Color(0xFF2E9D4F)
    val Warning = Color(0xFFF2A900)
    val Error = Color(0xFFD93025)
    val Running = Color(0xFF1A73E8)
    val Unknown = Color(0xFF9E9E9E)
}

@Composable
fun Status.color(): Color = when (this) {
    Status.OK -> StatusColors.Ok
    Status.WARNING -> StatusColors.Warning
    Status.ERROR -> StatusColors.Error
    Status.RUNNING -> StatusColors.Running
    Status.UNKNOWN -> StatusColors.Unknown
    Status.DISABLED -> MaterialTheme.colorScheme.outlineVariant
}

val Status.label: String
    get() = when (this) {
        Status.OK -> "OK"
        Status.WARNING -> "Warning"
        Status.ERROR -> "Error"
        Status.RUNNING -> "Checking"
        Status.UNKNOWN -> "Not checked"
        Status.DISABLED -> "Disabled"
    }

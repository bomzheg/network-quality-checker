package io.github.bomzheg.nqc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.bomzheg.nqc.net.Status

@Composable
fun StatusDot(status: Status, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Box(modifier.size(size + 6.dp), contentAlignment = Alignment.Center) {
        when (status) {
            Status.RUNNING -> CircularProgressIndicator(
                modifier = Modifier.size(size),
                strokeWidth = 2.dp,
                color = status.color(),
            )
            Status.DISABLED, Status.UNKNOWN -> Box(
                Modifier
                    .size(size)
                    .border(2.dp, status.color(), CircleShape),
            )
            else -> Box(
                Modifier
                    .size(size)
                    .background(status.color(), CircleShape),
            )
        }
    }
}

@Composable
fun StatusChip(status: Status, modifier: Modifier = Modifier) {
    val bg = status.color()
    val fg = if (status == Status.WARNING) Color.Black else Color.White
    Text(
        text = status.label,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

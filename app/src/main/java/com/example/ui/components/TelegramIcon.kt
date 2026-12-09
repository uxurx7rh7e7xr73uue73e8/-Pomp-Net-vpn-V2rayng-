package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Beautiful bespoke Telegram Paper Airplane Icon drawn natively via Canvas.
 */
@Composable
fun TelegramIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = Color(0xFF00E5FF)
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        val sx = w / 24f
        val sy = h / 24f

        // Draw classic Telegram paper airplane path
        val planePath = Path().apply {
            moveTo(2.5f * sx, 11.5f * sy)
            lineTo(20.5f * sx, 3.5f * sy)
            lineTo(17.5f * sx, 20.5f * sy)
            lineTo(12.0f * sx, 15.5f * sy)
            lineTo(8.5f * sx, 18.5f * sy)
            lineTo(9.2f * sx, 13.8f * sy)
            lineTo(17.0f * sx, 6.8f * sy)
            lineTo(7.5f * sx, 12.8f * sy)
            close()
        }

        drawPath(
            path = planePath,
            color = tint
        )
    }
}

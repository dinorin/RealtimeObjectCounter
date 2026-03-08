package com.dinorin.realtimeobjectcounter.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinorin.realtimeobjectcounter.data.DetectedObject

@Composable
fun BoundingBoxOverlay(
    detectedObjects: List<DetectedObject>,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        for (obj in detectedObjects) {
            val left   = obj.boundingBox.left   * size.width
            val top    = obj.boundingBox.top    * size.height
            val right  = obj.boundingBox.right  * size.width
            val bottom = obj.boundingBox.bottom * size.height
            val w = right - left
            val h = bottom - top

            // Translucent fill
            drawRoundRect(
                color = obj.color.copy(alpha = 0.12f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            // Border
            drawRoundRect(
                color = obj.color,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            // Corner accents
            val al = 16.dp.toPx(); val aw = 3.dp.toPx()
            drawLine(obj.color, Offset(left, top), Offset(left + al, top), aw)
            drawLine(obj.color, Offset(left, top), Offset(left, top + al), aw)
            drawLine(obj.color, Offset(right, top), Offset(right - al, top), aw)
            drawLine(obj.color, Offset(right, top), Offset(right, top + al), aw)
            drawLine(obj.color, Offset(left, bottom), Offset(left + al, bottom), aw)
            drawLine(obj.color, Offset(left, bottom), Offset(left, bottom - al), aw)
            drawLine(obj.color, Offset(right, bottom), Offset(right - al, bottom), aw)
            drawLine(obj.color, Offset(right, bottom), Offset(right, bottom - al), aw)

            // Label pill
            val label = "${obj.label}  ${(obj.confidence * 100).toInt()}%"
            val labelStyle = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            val measured = textMeasurer.measure(label, labelStyle)
            val padH = 6.dp.toPx(); val padV = 3.dp.toPx()
            val pillW = measured.size.width + padH * 2
            val pillH = measured.size.height + padV * 2
            val pillTop = (top - pillH - 2.dp.toPx()).coerceAtLeast(0f)

            drawRoundRect(
                color = obj.color,
                topLeft = Offset(left, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
            drawText(
                textMeasurer = textMeasurer,
                text = label,
                style = labelStyle,
                topLeft = Offset(left + padH, pillTop + padV),
            )
        }
    }
}

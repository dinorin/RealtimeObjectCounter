package com.dinorin.realtimeobjectcounter.data

import android.graphics.RectF
import androidx.compose.ui.graphics.Color

data class DetectedObject(
    val id: Int,
    val label: String,
    val confidence: Float,
    // Normalized coordinates 0..1 relative to image size
    val boundingBox: RectF,
    val color: Color,
)

fun List<DetectedObject>.countByLabel(): Map<String, Pair<Int, Color>> {
    val result = mutableMapOf<String, Pair<Int, Color>>()
    for (obj in this) {
        val current = result[obj.label]
        result[obj.label] = Pair((current?.first ?: 0) + 1, obj.color)
    }
    return result
}

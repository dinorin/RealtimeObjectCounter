package com.dinorin.realtimeobjectcounter.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dinorin.realtimeobjectcounter.data.DetectedObject
import com.dinorin.realtimeobjectcounter.data.countByLabel
import com.dinorin.realtimeobjectcounter.ui.theme.CyberCyan
import com.dinorin.realtimeobjectcounter.ui.theme.ErrorRed

@Composable
fun ObjectCountPanel(
    detectedObjects: List<DetectedObject>,
    isDetecting: Boolean,
    onToggleDetection: () -> Unit,
    onFlipCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val countMap = remember(detectedObjects) { detectedObjects.countByLabel() }
    val totalCount by animateIntAsState(
        targetValue = detectedObjects.size,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "totalCount",
    )

    Surface(
        modifier = modifier,
        color = Color(0xE6080C14),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 24.dp,
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .navigationBarsPadding(),
        ) {
            // Drag handle
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.25f), CircleShape),
                )
            }

            Spacer(Modifier.height(16.dp))

            // Count row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = totalCount.toString(),
                        fontSize = 56.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyberCyan,
                        lineHeight = 56.sp,
                    )
                    Text(
                        text = if (totalCount == 1) "OBJECT DETECTED" else "OBJECTS DETECTED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.5f),
                        letterSpacing = 2.sp,
                    )
                }
                IconButton(
                    onClick = onFlipCamera,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip", modifier = Modifier.size(22.dp))
                }
            }

            // Category chips
            if (countMap.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    items(countMap.entries.toList(), key = { it.key }) { (label, countColor) ->
                        ObjectCategoryChip(label = label, count = countColor.first, color = countColor.second)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Start / Stop button
            val btnColor by animateColorAsState(
                targetValue = if (isDetecting) ErrorRed else CyberCyan,
                label = "btnColor",
            )
            Button(
                onClick = onToggleDetection,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = btnColor, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = if (isDetecting) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isDetecting) "STOP DETECTION" else "START DETECTION",
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun ObjectCategoryChip(label: String, count: Int, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Surface(color = color, shape = CircleShape) {
                Text(
                    text = count.toString(),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

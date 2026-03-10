package com.mutual.taskerbation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mutual.taskerbation.data.DrawPoint
import com.mutual.taskerbation.data.WhiteboardStroke
import com.mutual.taskerbation.data.WorkspaceData
import kotlin.math.roundToInt

@Composable
fun WhiteboardScreen(
    workspace: WorkspaceData,
    onAddStroke: (List<DrawPoint>, Long, Float) -> Unit,
    onClearWhiteboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = remember {
        listOf(
            Color(0xFF2D3436), // Dark
            Color(0xFF0984E3), // Blue
            Color(0xFF00B894), // Green
            Color(0xFFD63031), // Red
            Color(0xFFE17055), // Orange
            Color(0xFF6C5CE7), // Purple
        )
    }
    var selectedColorArgb by rememberSaveable { mutableStateOf(palette.first().toArgb()) }
    var strokeWidth by rememberSaveable { mutableStateOf(8f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Toolbar Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Gesture, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Creative Space", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onClearWhiteboard) {
                        Icon(Icons.Default.ClearAll, "Clear", tint = MaterialTheme.colorScheme.error)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    palette.forEach { color ->
                        val selected = selectedColorArgb == color.toArgb()
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorArgb = color.toArgb() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Size", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                    Slider(
                        value = strokeWidth,
                        onValueChange = { strokeWidth = it },
                        valueRange = 2f..30f,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    )
                    Text("${strokeWidth.roundToInt()}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Canvas Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(4.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
        ) {
            DrawingBoard(
                strokes = workspace.whiteboard,
                colorArgb = selectedColorArgb,
                strokeWidth = strokeWidth,
                onStrokeCommitted = onAddStroke,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun DrawingBoard(
    strokes: List<WhiteboardStroke>,
    colorArgb: Int,
    strokeWidth: Float,
    onStrokeCommitted: (List<DrawPoint>, Long, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    Canvas(
        modifier = modifier
            .pointerInput(colorArgb, strokeWidth) {
                detectDragGestures(
                    onDragStart = { start ->
                        currentPoints = listOf(start)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        currentPoints = currentPoints + change.position
                    },
                    onDragEnd = {
                        if (currentPoints.size >= 2) {
                            onStrokeCommitted(
                                currentPoints.map { point -> DrawPoint(x = point.x, y = point.y) },
                                colorArgb.toLong() and 0xFFFFFFFFL,
                                strokeWidth,
                            )
                        }
                        currentPoints = emptyList()
                    },
                    onDragCancel = {
                        currentPoints = emptyList()
                    },
                )
            },
    ) {
        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            drawStrokePoints(
                points = stroke.points.map { Offset(it.x, it.y) },
                color = Color((stroke.colorArgb and 0xFFFFFFFFL).toInt()),
                width = stroke.width,
            )
        }
        drawStrokePoints(
            points = currentPoints,
            color = Color(colorArgb),
            width = strokeWidth,
        )
    }
}

private fun DrawScope.drawStrokePoints(points: List<Offset>, color: Color, width: Float) {
    if (points.size < 2) return
    for (index in 1 until points.size) {
        drawLine(
            color = color,
            start = points[index - 1],
            end = points[index],
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
    }
}

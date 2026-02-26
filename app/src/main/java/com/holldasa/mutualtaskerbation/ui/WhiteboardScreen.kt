package com.holldasa.mutualtaskerbation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.holldasa.mutualtaskerbation.data.DrawPoint
import com.holldasa.mutualtaskerbation.data.WhiteboardStroke
import com.holldasa.mutualtaskerbation.data.WorkspaceData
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
            Color(0xFF111827),
            Color(0xFF0D6EFD),
            Color(0xFF198754),
            Color(0xFFDC3545),
            Color(0xFFF59F00),
        )
    }
    var selectedColorArgb by rememberSaveable { mutableStateOf(palette.first().toArgb()) }
    var strokeWidth by rememberSaveable { mutableStateOf(6f) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "Shared Whiteboard", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Sketch ideas, export a sync pack, and friends can import your updates.",
                    style = MaterialTheme.typography.bodySmall,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { color ->
                        val selected = selectedColorArgb == color.toArgb()
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White,
                                    shape = CircleShape,
                                )
                                .background(color = color, shape = CircleShape)
                                .clickable { selectedColorArgb = color.toArgb() },
                        )
                    }
                }

                Text(
                    text = "Brush: ${strokeWidth.roundToInt()} px",
                    style = MaterialTheme.typography.bodySmall,
                )
                Slider(
                    value = strokeWidth,
                    onValueChange = { strokeWidth = it },
                    valueRange = 2f..18f,
                )
                Button(onClick = onClearWhiteboard) {
                    Text("Clear board")
                }
            }
        }

        DrawingBoard(
            strokes = workspace.whiteboard,
            colorArgb = selectedColorArgb,
            strokeWidth = strokeWidth,
            onStrokeCommitted = onAddStroke,
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
        )

        if (workspace.whiteboard.isNotEmpty()) {
            Text(
                text = "Current strokes: ${workspace.whiteboard.size}",
                style = MaterialTheme.typography.bodySmall,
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
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(16.dp))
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
            drawStrokePoints(
                points = stroke.points.map { Offset(it.x, it.y) },
                color = Color(stroke.colorArgb.toInt()),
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

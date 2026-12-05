package com.fiha.docscan.ui.tools

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.fiha.docscan.util.SignaturePlacement

private data class DrawnStroke(
    val points: List<Offset>,
    val color: Color
)

@Composable
fun SignaturePadDialog(
    pageNumber: Int,
    onDismiss: () -> Unit,
    onApplySignature: (Bitmap, SignaturePlacement) -> Unit
) {
    val inkColors = remember {
        listOf(
            Color(0xFF111827), // Deep Ink Black
            Color(0xFF1D4ED8), // Classic Fountain Blue
            Color(0xFF0C6E63)  // FihaScan Emerald
        )
    }

    var selectedColorIndex by remember { mutableIntStateOf(0) }
    var placement by remember { mutableStateOf(SignaturePlacement.BOTTOM_RIGHT) }
    val strokes = remember { mutableStateListOf<DrawnStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 320)) }

    val activeColor = inkColors[selectedColorIndex]
    val hasInk = strokes.isNotEmpty() || activePoints.size > 1

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Draw,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Tanda Tangan (Hal $pageNumber)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Ink color selector + Clear button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        inkColors.forEachIndexed { idx, color ->
                            val selected = idx == selectedColorIndex
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                2.5.dp,
                                                MaterialTheme.colorScheme.tertiary,
                                                CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { selectedColorIndex = idx }
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            strokes.clear()
                            activePoints = emptyList()
                        },
                        enabled = hasInk
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bersihkan")
                    }
                }

                // Drawing Canvas
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFFDF8),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(selectedColorIndex) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        activePoints = listOf(start)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activePoints = activePoints + change.position
                                    },
                                    onDragEnd = {
                                        if (activePoints.isNotEmpty()) {
                                            strokes.add(DrawnStroke(activePoints, activeColor))
                                            activePoints = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        activePoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        if (!hasInk) {
                            Text(
                                text = "Goreskan tanda tangan di sini",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle baseline guide
                            drawLine(
                                color = Color(0xFFE2E8F0),
                                start = Offset(24f, size.height * 0.78f),
                                end = Offset(size.width - 24f, size.height * 0.78f),
                                strokeWidth = 2f
                            )

                            val allStrokes = if (activePoints.isNotEmpty()) {
                                strokes + DrawnStroke(activePoints, activeColor)
                            } else {
                                strokes
                            }

                            allStrokes.forEach { stroke ->
                                if (stroke.points.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(stroke.points.first().x, stroke.points.first().y)
                                        for (i in 1 until stroke.points.size) {
                                            lineTo(stroke.points[i].x, stroke.points[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = stroke.color,
                                        style = Stroke(
                                            width = 7f,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Placement selector
                Text(
                    text = "Posisi tempel:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SignaturePlacement.entries.forEach { option ->
                        val selected = option == placement
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { placement = option },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bitmap = renderStrokesToBitmap(
                        strokes = strokes.toList(),
                        width = canvasSize.width.coerceAtLeast(300),
                        height = canvasSize.height.coerceAtLeast(160)
                    )
                    onApplySignature(bitmap, placement)
                },
                enabled = hasInk,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Tempel ke PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

private fun renderStrokesToBitmap(
    strokes: List<DrawnStroke>,
    width: Int,
    height: Int
): Bitmap {
    val scale = 2
    val outW = width * scale
    val outH = height * scale
    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    strokes.forEach { stroke ->
        if (stroke.points.size >= 2) {
            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = stroke.color.toArgb()
                style = AndroidPaint.Style.STROKE
                strokeWidth = 7f * scale
                strokeCap = AndroidPaint.Cap.ROUND
                strokeJoin = AndroidPaint.Join.ROUND
            }
            val path = AndroidPath().apply {
                moveTo(stroke.points.first().x * scale, stroke.points.first().y * scale)
                for (i in 1 until stroke.points.size) {
                    lineTo(stroke.points[i].x * scale, stroke.points[i].y * scale)
                }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bitmap
}

package com.fiha.docscan.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom drawn FihaScan brand emblem mirroring the adaptive launcher icon:
 * folded archival sheet + viewfinder brackets + amber scan beam.
 */
@Composable
fun FihaScanLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        primary,
                        MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Paper sheet with folded corner
            val sheetLeft = w * 0.28f
            val sheetTop = h * 0.22f
            val sheetRight = w * 0.72f
            val sheetBottom = h * 0.78f
            val fold = w * 0.13f

            val paperPath = Path().apply {
                moveTo(sheetLeft, sheetTop)
                lineTo(sheetRight - fold, sheetTop)
                lineTo(sheetRight, sheetTop + fold)
                lineTo(sheetRight, sheetBottom)
                lineTo(sheetLeft, sheetBottom)
                close()
            }
            drawPath(path = paperPath, color = Color(0xFFFFFDF8))

            // Fold triangle
            val foldPath = Path().apply {
                moveTo(sheetRight - fold, sheetTop)
                lineTo(sheetRight - fold, sheetTop + fold)
                lineTo(sheetRight, sheetTop + fold)
                close()
            }
            drawPath(path = foldPath, color = primaryContainer)

            // Stylized ink lines
            val strokeThin = w * 0.045f
            drawLine(
                color = primary,
                start = Offset(w * 0.36f, h * 0.41f),
                end = Offset(w * 0.56f, h * 0.41f),
                strokeWidth = strokeThin,
                cap = StrokeCap.Round
            )
            drawLine(
                color = primary.copy(alpha = 0.45f),
                start = Offset(w * 0.36f, h * 0.65f),
                end = Offset(w * 0.62f, h * 0.65f),
                strokeWidth = strokeThin * 0.85f,
                cap = StrokeCap.Round
            )

            // Subtle glow band under scan beam
            drawRoundRect(
                color = tertiary.copy(alpha = 0.25f),
                topLeft = Offset(w * 0.18f, h * 0.49f),
                size = Size(w * 0.64f, h * 0.10f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
            )

            // Crisp amber scan beam
            drawLine(
                color = tertiary,
                start = Offset(w * 0.18f, h * 0.54f),
                end = Offset(w * 0.82f, h * 0.54f),
                strokeWidth = w * 0.055f,
                cap = StrokeCap.Round
            )

            // Viewfinder corner brackets
            val bracketStroke = Stroke(
                width = w * 0.052f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            val m = w * 0.17f
            val arm = w * 0.13f

            // Top-Left
            drawPath(
                path = Path().apply {
                    moveTo(m, m + arm)
                    lineTo(m, m)
                    lineTo(m + arm, m)
                },
                color = primaryContainer,
                style = bracketStroke
            )
            // Top-Right
            drawPath(
                path = Path().apply {
                    moveTo(w - m - arm, m)
                    lineTo(w - m, m)
                    lineTo(w - m, m + arm)
                },
                color = primaryContainer,
                style = bracketStroke
            )
            // Bottom-Left
            drawPath(
                path = Path().apply {
                    moveTo(m, h - m - arm)
                    lineTo(m, h - m)
                    lineTo(m + arm, h - m)
                },
                color = primaryContainer,
                style = bracketStroke
            )
            // Bottom-Right
            drawPath(
                path = Path().apply {
                    moveTo(w - m - arm, h - m)
                    lineTo(w - m, h - m)
                    lineTo(w - m, h - m - arm)
                },
                color = primaryContainer,
                style = bracketStroke
            )
        }
    }
}

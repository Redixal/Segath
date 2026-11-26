package com.example.segath.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Lleva cada valor al rango 0..1 (acotado). Con rango plano devuelve 0.5 para todos. */
fun normalizeSeries(values: List<Float>, min: Float, max: Float): List<Float> {
    if (values.isEmpty()) return emptyList()
    if (max <= min) return values.map { 0.5f }
    return values.map { ((it - min) / (max - min)).coerceIn(0f, 1f) }
}

/** Mini gráfico de tendencia; con menos de 2 puntos no dibuja nada. */
@Composable
fun Sparkline(
    values: List<Float>,
    color: Color,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val points = normalizeSeries(values, range.start, range.endInclusive)
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { index, normalized ->
            val x = stepX * index
            val y = size.height * (1f - normalized)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val last = points.last()
        drawCircle(
            color = color,
            radius = 3.5.dp.toPx(),
            center = Offset(size.width, size.height * (1f - last))
        )
    }
}

package com.islamic.sangi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.withTransform
import com.islamic.sangi.ui.theme.Palette

private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

private const val BADGE = "M60 5 C65 15 73 18 84 22 C97 28 102 40 112 60 C102 80 97 92 84 98 C73 102 65 105 60 115 C55 105 47 102 36 98 C23 92 18 80 8 60 C18 40 23 28 36 22 C47 18 55 15 60 5Z"

/** Gold/green badge from the HTML player (SVG viewBox 120x120), drawn natively with the same gradients. */
@Composable
fun PlayerBadge(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 120f
        scale(s, pivot = Offset.Zero) {
            fun gold(path: Path): Brush {
                val b = path.getBounds()
                return Brush.verticalGradient(
                    0f to Palette.Gold82, 0.55f to Palette.Gold61, 1f to Palette.Gold45,
                    startY = b.top, endY = b.bottom,
                )
            }
            fun page(path: Path): Brush {
                val b = path.getBounds()
                return Brush.verticalGradient(listOf(Palette.Gold91, Palette.Gold61_a), startY = b.top, endY = b.bottom)
            }
            val badge = p(BADGE)
            // bounding-box radial gradient: center (.5,.45) radius .6 of bbox
            val bb = badge.getBounds()
            drawPath(
                badge,
                Brush.radialGradient(
                    listOf(Palette.Green27, Palette.Green12),
                    center = Offset(bb.left + bb.width * .5f, bb.top + bb.height * .45f),
                    radius = bb.width * .6f,
                ),
            )
            drawPath(badge, gold(badge), style = Stroke(3.5f, join = StrokeJoin.Round))
            // inner dashed outline scaled .84 around the center
            withTransform({ scale(.84f, .84f, Offset(60f, 60f)) }) {
                drawPath(
                    badge, Palette.Gold61,
                    style = Stroke(1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))),
                )
            }
            drawCircle(Palette.Green12.copy(alpha = .55f), 27f, Offset(60f, 63f))
            val arc = p("M35 68C33 30 87 30 85 68")
            drawPath(arc, gold(arc), style = Stroke(5f, cap = StrokeCap.Round))
            listOf(29f, 80f).forEach { x ->
                val r = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x, 60f, x + 11f, 82f, CornerRadius(5.5f))) }
                drawPath(r, gold(r))
            }
            val l = p("M60 84L42 78V56Q51 53 60 58Z"); drawPath(l, page(l))
            val r = p("M60 84L78 78V56Q69 53 60 58Z"); drawPath(r, page(r))
            drawPath(
                p("M46 63h10M46 68h10M46 73h10M64 63h10M64 68h10M64 73h10"), Palette.Gold45.copy(alpha = .8f),
                style = Stroke(1f, cap = StrokeCap.Round),
            )
            drawPath(p("M60 58V84"), Palette.Gold45, style = Stroke(1.2f))
            val base = p("M44 88L60 82L76 88L72 92L60 87.5L48 92Z"); drawPath(base, gold(base))
            drawPath(
                p("M60 53V47M51 55L48 50M69 55L72 50"), Palette.Gold75,
                style = Stroke(2f, cap = StrokeCap.Round),
            )
        }
    }
}

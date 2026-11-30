package com.islamic.sangi.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * CSS `linear-gradient(<angle>deg, ...)`: 0deg points up, 90deg right; the gradient line is sized so the
 * corners get the first/last color exactly like the browser.
 */
fun cssLinearGradient(angleDeg: Float, colors: List<Color>, stops: List<Float>? = null): Brush =
    object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
            val a = Math.toRadians(angleDeg.toDouble())
            val dx = sin(a).toFloat()
            val dy = (-cos(a)).toFloat()
            val len = (abs(size.width * sin(a)) + abs(size.height * cos(a))).toFloat()
            val c = Offset(size.width / 2f, size.height / 2f)
            val half = Offset(dx * len / 2f, dy * len / 2f)
            return LinearGradientShader(c - half, c + half, colors, stops)
        }
    }

/**
 * CSS `radial-gradient(rx ry at cx cy, color 0, color(alpha 0) stop)`: an elliptical glow. Compose only has circular
 * radial gradients, so the circle is squashed vertically to the ellipse. Sizes in px.
 */
fun DrawScope.cssEllipseGlow(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, endStop: Float) {
    val s = ry / rx
    val clear = color.copy(alpha = 0f)
    withTransform({ scale(1f, s, Offset(cx, cy)) }) {
        drawRect(
            brush = Brush.radialGradient(
                0f to color, endStop to clear, 1f to clear,
                center = Offset(cx, cy), radius = rx,
            ),
            topLeft = Offset(0f, cy - cy / s),
            size = Size(size.width, size.height / s),
        )
    }
}

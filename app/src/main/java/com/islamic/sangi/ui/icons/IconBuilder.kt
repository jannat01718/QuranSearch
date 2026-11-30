package com.islamic.sangi.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.islamic.sangi.ui.theme.Palette

private fun nodes(d: String) = PathParser().parsePathString(d).toNodes()

/** Filled icon (SVG class "ico-solid"). Tint it with Icon(tint = ...). */
fun solidIcon(name: String, d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(nodes(d), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
    }.build()

/** Outline icon: round caps/joins, no fill (same as the CSS .ico rules). */
fun strokeIcon(name: String, width: Float, vararg d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        d.forEach {
            addPath(
                nodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/** Home "next prayer" alarm icon: white body, gold hand (colors are baked in, use Image not Icon). */
fun nextPrayerIcon(): ImageVector =
    ImageVector.Builder("NextPrayer", 24.dp, 24.dp, 24f, 24f).apply {
        val white = SolidColor(Color.White)
        addPath(nodes("M4 9A3.18 3.18 0 0 1 8.5 4.5Z"), fill = white)
        addPath(nodes("M20 9A3.18 3.18 0 0 0 15.5 4.5Z"), fill = white)
        addPath(
            nodes("M5.5,13.5 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0"),
            stroke = white, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            nodes("M7 19.2l-1.4 2M17 19.2l1.4 2"),
            stroke = white, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        addPath(
            nodes("M12 9.6V13.5H8.6"),
            stroke = SolidColor(Palette.Gold77), strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

/** Quran Audio page: the wave badge on the selected reciter chip (colors baked in, use Image not Icon). */
fun aqWaveIcon(): ImageVector =
    ImageVector.Builder("AqWave", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            nodes("M1,12 a11,11 0 1,0 22,0 a11,11 0 1,0 -22,0"),
            stroke = SolidColor(Palette.Lime58), strokeLineWidth = 1.5f,
        )
        addPath(
            nodes("M8 10v4M10.5 7v10M13 9v6M15.5 8v8"),
            stroke = SolidColor(Palette.Gold63), strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

/** Outline icon that can also be filled (HTML `.bm.on .ico { fill: currentColor }`): same stroke rules, fill = the tint. */
fun strokeFillIcon(name: String, width: Float, d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            nodes(d),
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

/** Home player bookmark (HTML `.pl-mark svg`: viewBox 24x28, stroke 1.8, filled when pressed). */
fun playerMarkIcon(name: String, filled: Boolean): ImageVector =
    ImageVector.Builder(name, 24.dp, 28.dp, 24f, 28f).apply {
        addPath(
            nodes("M4 2h16v24l-8-6-8 6z"),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

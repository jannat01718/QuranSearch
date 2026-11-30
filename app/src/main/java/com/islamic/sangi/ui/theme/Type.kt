@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
package com.islamic.sangi.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.islamic.sangi.R

/*
 * Fonts: put these VARIABLE .ttf files (from fonts.google.com) in res/font/:
 *   noto_serif_bengali.ttf, noto_sans_bengali.ttf, noto_naskh_arabic.ttf
 * HTML stack: body = Noto Serif + Noto Serif Bengali, ui = Noto Sans Bengali, arabic = Noto Naskh Arabic.
 * Compose has no per-glyph fallback between app fonts, so Noto Serif Bengali (which has Latin glyphs) is used for body.
 */
// The three font files are not in the project yet, so these use the phone's own fonts (Android ships Noto Sans / Serif
// Bengali and an Arabic font). To use the exact HTML fonts: put the three .ttf files in res/font/ and swap in the block below.
val FontBody: FontFamily = FontFamily.Serif
val FontUi: FontFamily = FontFamily.SansSerif
private fun variable(res: Int, w: Int) = Font(
    res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)
// Noto Naskh Arabic (variable font, res/font/noto_naskh_arabic.ttf). The Bengali fonts are still the system ones.
val FontArabic = FontFamily(
    variable(R.font.noto_naskh_arabic, 400), variable(R.font.noto_naskh_arabic, 500),
    variable(R.font.noto_naskh_arabic, 600), variable(R.font.noto_naskh_arabic, 700),
)

/* With the Bengali font files in res/font/ (noto_serif_bengali.ttf, noto_sans_bengali.ttf), replace FontBody / FontUi above with:
val FontBody = FontFamily(variable(R.font.noto_serif_bengali, 400), variable(R.font.noto_serif_bengali, 500),
    variable(R.font.noto_serif_bengali, 600), variable(R.font.noto_serif_bengali, 700))
val FontUi = FontFamily(variable(R.font.noto_sans_bengali, 400), variable(R.font.noto_sans_bengali, 500),
    variable(R.font.noto_sans_bengali, 600), variable(R.font.noto_sans_bengali, 700))
*/

/** CSS font-size scale: --fs-1 14, --fs-2/3 16, --fs-4..6 18, --fs-7/8 22, --fs-9 24, --fs-10 28 */
object Fs {
    val s1 = 14.sp; val s2 = 16.sp; val s3 = 16.sp; val s4 = 18.sp; val s7 = 22.sp; val s9 = 24.sp; val s10 = 28.sp
}

/** Builds a style that behaves like CSS: line-height as a multiple of size, no Android font padding. */
fun cssText(
    size: TextUnit, weight: Int = 400, lineHeight: Float = 1.65f, family: FontFamily = FontBody,
) = TextStyle(
    fontFamily = family, fontSize = size, fontWeight = FontWeight(weight),
    lineHeight = (size.value * lineHeight).sp, letterSpacing = 0.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

val AppTypography = Typography(bodyLarge = cssText(Fs.s2), bodyMedium = cssText(Fs.s2), titleLarge = cssText(Fs.s7, 600))

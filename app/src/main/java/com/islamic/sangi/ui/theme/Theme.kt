package com.islamic.sangi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Mirrors the CSS custom properties of the HTML prototype (:root and [data-theme="dark"]). */
@Immutable
data class AppColors(
    val muted: Color, val muted2: Color, val g: Color, val gd: Color, val mint: Color, val pale: Color,
    val line: Color, val ink: Color, val rowLine: Color, val gHi: Color, val gMid: Color, val gLo: Color,
    val gInk: Color, val gDk: Color, val gT: Color, val gT2: Color,
    val plGoldHi: Color, val plGold: Color, val plGoldLo: Color, val goldSoft: Color, val gold: Color,
    val white: Color, val surface: Color, val page: Color, val tint: Color, val tint2: Color,
    val ink2: Color, val goldText: Color, val cream: Color, val cream2: Color, val cream3: Color,
    val creamLine: Color, val rule: Color, val bmOn: Color, val north: Color, val isDark: Boolean,
)

val LightAppColors = AppColors(
    muted = LightMuted, muted2 = LightMuted2, g = LightG, gd = LightGd, mint = LightMint, pale = LightPale,
    line = LightLine, ink = LightInk, rowLine = LightRowLine, gHi = LightGHi, gMid = LightGMid, gLo = LightGLo,
    gInk = LightGInk, gDk = LightGDk, gT = LightGT, gT2 = LightGT2,
    plGoldHi = LightPlGoldHi, plGold = LightPlGold, plGoldLo = LightPlGoldLo, goldSoft = LightGoldSoft,
    gold = LightGold, white = LightWhite, surface = LightSurface, page = LightPage, tint = LightTint,
    tint2 = LightTint2, ink2 = LightInk2, goldText = LightGoldText, cream = LightCream, cream2 = LightCream2,
    cream3 = LightCream3, creamLine = LightCreamLine, rule = LightRule, bmOn = LightBmOn, north = LightNorth,
    isDark = false,
)

// Dark theme only overrides some variables in the CSS; the rest stay as in light.
val DarkAppColors = LightAppColors.copy(
    muted = DarkMuted, muted2 = DarkMuted2, line = DarkLine, mint = DarkMint, pale = DarkPale, ink = DarkInk,
    rowLine = DarkRowLine, surface = DarkSurface, page = DarkPage, cream = DarkCream, cream2 = DarkCream2,
    cream3 = DarkCream3, creamLine = DarkCreamLine, tint = DarkTint, tint2 = DarkTint2, rule = DarkRule,
    ink2 = DarkInk2, goldText = DarkGoldText, gT = DarkGT, gT2 = DarkGT2, gInk = DarkGInk, gDk = DarkGDk,
    isDark = true,
)

/** Radius tokens (--r-sm/md/lg/xl). */
object Radius {
    val sm = 6.dp
    val md = 8.dp
    val lg = 8.dp
    val xl = 12.dp
}

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

@Composable
fun IslamicSangiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (darkTheme) DarkAppColors else LightAppColors
    val scheme = if (darkTheme) {
        darkColorScheme(primary = c.g, background = c.page, surface = c.surface, onSurface = c.ink, onBackground = c.ink)
    } else {
        lightColorScheme(primary = c.g, background = c.page, surface = c.surface, onSurface = c.ink, onBackground = c.ink)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}

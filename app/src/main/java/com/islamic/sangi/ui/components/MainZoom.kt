package com.islamic.sangi.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** HTML `html[data-size=small|large] main { zoom: .92 | 1.1 }`. AppNav provides it from the saved Font Size. */
val LocalSizeZoom = compositionLocalOf { 1f }

/**
 * Wrap only the scrolling body of a screen (the HTML `main`), not the header or bottom bar, which the CSS
 * zoom does not touch. Scales dp and sp together, like CSS zoom.
 */
@Composable
fun MainZoom(content: @Composable () -> Unit) {
    val zoom = LocalSizeZoom.current
    val d = LocalDensity.current
    if (zoom == 1f) {
        content()
    } else {
        CompositionLocalProvider(LocalDensity provides Density(d.density * zoom, d.fontScale)) { content() }
    }
}

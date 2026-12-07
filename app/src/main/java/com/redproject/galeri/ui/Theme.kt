package com.redproject.galeri.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Light = lightColorScheme(
    primary = Color(0xFF2563EB),
    background = Color(0xFFFAFAFB),
    surface = Color(0xFFFAFAFB),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF93B4FF),
    background = Color(0xFF0F1115),
    surface = Color(0xFF0F1115),
)

/** Material You: warna mengikuti wallpaper di Android 12+, light/dark mengikuti sistem. */
@Composable
fun GaleriTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        val ctx = LocalContext.current
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) Dark else Light
    MaterialTheme(colorScheme = scheme, content = content)
}

package com.raufzen.pocketchat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PocketColors = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3A2E86),
    onPrimaryContainer = Color(0xFFE6E1FF),
    secondaryContainer = Color(0xFF2A2A34),
    onSecondaryContainer = Color(0xFFEDEDF5),
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFEDEDF5),
    surface = Color(0xFF15151B),
    onSurface = Color(0xFFEDEDF5),
    surfaceVariant = Color(0xFF23232C),
    onSurfaceVariant = Color(0xFFC7C7D3),
    error = Color(0xFFFF6B6B)
)

@Composable
fun PocketTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PocketColors, content = content)
}

package com.assist.volumeassistoverlay

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.lightColors
import androidx.compose.material.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Purple500 = Color(0xFF7C53FF)
private val Purple700 = Color(0xFF5B3BDB)
private val White = Color(0xFFFFFFFF)
private val Gray900 = Color(0xFF111827)
private val LightBackground = Color(0xFFF9F8FF)

private val LightColors = lightColors(
    primary = Purple500,
    primaryVariant = Purple700,
    secondary = Color(0xFF9C73FF),
    surface = White,
    background = LightBackground,
    onPrimary = White,
    onBackground = Gray900,
    onSurface = Gray900
)

private val DefaultShapes = Shapes(
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
)

@Composable
fun VolumeAssistOverlayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colors = LightColors,
        typography = androidx.compose.material.Typography(),
        shapes = DefaultShapes,
        content = content
    )
}

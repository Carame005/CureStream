package com.curestream.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Rose = Color(0xFFF4B8C8)
val RoseDeep = Color(0xFFE58AA4)
val Sky = Color(0xFFB9DDF2)
val Cream = Color(0xFFFFF6EA)
val Lavender = Color(0xFFD9C8F0)
val Ink = Color(0xFF4A3D55)
val PlaceholderGray = Color(0xFFBDBDBD)
val PlaceholderText = Color(0xFF2F2F2F)

private val Colors = lightColorScheme(
    primary = RoseDeep,
    secondary = Sky,
    background = Cream,
    surface = Color(0xFFFFFDFB),
    onPrimary = Color.White,
    onBackground = Ink,
    onSurface = Ink,
)

@Composable
fun CureStreamTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

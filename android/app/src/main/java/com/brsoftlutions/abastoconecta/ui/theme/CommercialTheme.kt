package com.brsoftlutions.abastoconecta.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bosque = Color(0xFF142D26)
val Lima = Color(0xFFCBEA69)
val Marfil = Color(0xFFF7F7F2)
val Carbon = Color(0xFF171917)
val VerdeSuave = Color(0xFFE6EDE4)
val TextoSecundario = Color(0xFF53615A)

private val paleta = lightColorScheme(
    primary = Bosque, onPrimary = Color.White,
    primaryContainer = Lima, onPrimaryContainer = Bosque,
    secondary = Color(0xFF476750), onSecondary = Color.White,
    secondaryContainer = VerdeSuave, onSecondaryContainer = Bosque,
    background = Marfil, onBackground = Carbon,
    surface = Color.White, onSurface = Carbon,
    surfaceVariant = VerdeSuave, onSurfaceVariant = TextoSecundario,
    outline = Color(0xFF78867D), outlineVariant = Color(0xFFD9DFD7),
    error = Color(0xFF9B3029), onError = Color.White,
    errorContainer = Color(0xFFFCE5E1), onErrorContainer = Color(0xFF76251F)
)
private val tipo = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
)
@Composable
fun CommercialTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = paleta, typography = tipo, content = content)
}

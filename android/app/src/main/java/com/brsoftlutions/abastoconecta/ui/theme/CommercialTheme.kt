package com.brsoftlutions.abastoconecta.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bosque = Color(0xFF142D26)
val Lima = Color(0xFFCBEA69)
val Marfil = Color(0xFFF1F0E8)
val Carbon = Color(0xFF171917)
val VerdeSuave = Color(0xFFE9F0E2)
val TextoSecundario = Color(0xFF54635B)

private val paleta = lightColorScheme(
    primary = Bosque, onPrimary = Color.White,
    primaryContainer = Lima, onPrimaryContainer = Bosque,
    secondary = Color(0xFF306749), onSecondary = Color.White,
    secondaryContainer = VerdeSuave, onSecondaryContainer = Bosque,
    background = Marfil, onBackground = Carbon,
    surface = Color.White, onSurface = Carbon,
    surfaceVariant = VerdeSuave, onSurfaceVariant = TextoSecundario,
    outline = Color(0xFF78867D), outlineVariant = Color(0xFFE0E2D8),
    error = Color(0xFF9B3029), onError = Color.White,
    errorContainer = Color(0xFFFCE5E1), onErrorContainer = Color(0xFF76251F)
)

// The optional resources are installed from the original Google Fonts repository.
// If they are absent, the app remains compilable and uses its native sans serif.
@OptIn(ExperimentalTextApi::class)
private fun family(id: Int): FontFamily = if (id == 0) FontFamily.SansSerif else FontFamily(
    Font(id,weight=FontWeight.Normal,variationSettings=FontVariation.Settings(FontVariation.weight(400))),
    Font(id,weight=FontWeight.Medium,variationSettings=FontVariation.Settings(FontVariation.weight(500))),
    Font(id,weight=FontWeight.SemiBold,variationSettings=FontVariation.Settings(FontVariation.weight(600))),
    Font(id,weight=FontWeight.Bold,variationSettings=FontVariation.Settings(FontVariation.weight(700)))
)

private fun typography(heading: FontFamily, body: FontFamily): Typography {
    fun style(font:FontFamily, weight:FontWeight, size:Int, line:Int, tracking:Float=0f)=TextStyle(fontFamily=font,fontWeight=weight,fontSize=size.sp,lineHeight=line.sp,letterSpacing=tracking.sp)
    return Typography(
        displayLarge=style(heading,FontWeight.Bold,48,53,-1.8f),
        displayMedium=style(heading,FontWeight.Bold,40,45,-1.3f),
        displaySmall=style(heading,FontWeight.Bold,34,39,-1f),
        headlineLarge=style(heading,FontWeight.Bold,30,35,-.8f),
        headlineMedium=style(heading,FontWeight.Bold,25,30,-.5f),
        headlineSmall=style(heading,FontWeight.Bold,21,26,-.45f),
        titleLarge=style(heading,FontWeight.Bold,19,25,-.35f),
        titleMedium=style(body,FontWeight.SemiBold,16,21,-.1f),
        titleSmall=style(body,FontWeight.SemiBold,14,19),
        bodyLarge=style(body,FontWeight.Normal,16,23),
        bodyMedium=style(body,FontWeight.Normal,14,20),
        bodySmall=style(body,FontWeight.Normal,12,17),
        labelLarge=style(body,FontWeight.SemiBold,14,19),
        labelMedium=style(body,FontWeight.Medium,12,16,.1f),
        labelSmall=style(body,FontWeight.Medium,11,15,.15f)
    )
}

@Composable
fun CommercialTheme(content: @Composable () -> Unit) {
    val context=LocalContext.current
    val tipo=remember(context) {
        val heading=context.resources.getIdentifier("manrope_variable","font",context.packageName)
        val body=context.resources.getIdentifier("dm_sans_variable","font",context.packageName)
        typography(family(heading),family(body))
    }
    MaterialTheme(colorScheme=paleta,typography=tipo,content=content)
}

package br.julio.postits.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import br.julio.postits.Tema
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import br.julio.postits.R

val Caveat = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))
val PatrickHand = FontFamily(Font(R.font.patrick_hand))

val Tinta = Color(0xFF2B2414)
val TintaSec = Color(0xFF6B5D2E)
val Laranja = Color(0xFFD9480F)
val Mesa = Color(0xFFF2ECDD)

private val cores = lightColorScheme(
    primary = Color(0xFFBB400E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0CF),
    onPrimaryContainer = Color(0xFF5A1D04),
    secondary = TintaSec,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E3B5),
    onSecondaryContainer = Tinta,
    background = Mesa,
    onBackground = Tinta,
    surface = Mesa,
    onSurface = Tinta,
    surfaceVariant = Color(0xFFE9E0C8),
    onSurfaceVariant = TintaSec,
    surfaceContainer = Color(0xFFF7F2E6),
    surfaceContainerHigh = Color(0xFFFBF7EC),
    surfaceContainerHighest = Color(0xFFFFFBF2),
    surfaceContainerLow = Color(0xFFF4EFE2),
    outline = Color(0xFFAE9F76),
    outlineVariant = Color(0xFFD8CCA8),
    error = Color(0xFFB3261E),
)

private val noturnas = darkColorScheme(
    primary = Color(0xFFFFB389), onPrimary = Color(0xFF491C04),
    primaryContainer = Color(0xFF6B351C), onPrimaryContainer = Color(0xFFFFDCC8),
    secondary = Color(0xFFDFC699), onSecondary = Color(0xFF3A2E1E),
    secondaryContainer = Color(0xFF554534), onSecondaryContainer = Color(0xFFFFECD5),
    background = Color(0xFF1E2124), onBackground = Color(0xFFFAF4E9),
    surface = Color(0xFF23262A), onSurface = Color(0xFFFAF4E9),
    surfaceVariant = Color(0xFF3D4044), onSurfaceVariant = Color(0xFFDDD6CA),
    surfaceContainer = Color(0xFF292D31), surfaceContainerHigh = Color(0xFF303539),
    surfaceContainerHighest = Color(0xFF393E42), outline = Color(0xFFACA69D),
)

private fun p(size: Int, line: Int = size + 6) =
    TextStyle(fontFamily = PatrickHand, fontSize = size.sp, lineHeight = line.sp)

private fun c(size: Int) =
    TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size + 4).sp)

private val tipografia = Typography(
    displayLarge = c(52), displayMedium = c(44), displaySmall = c(38),
    headlineLarge = c(36), headlineMedium = c(32), headlineSmall = c(28),
    titleLarge = c(30), titleMedium = p(19), titleSmall = p(17),
    bodyLarge = p(18), bodyMedium = p(17), bodySmall = p(15),
    labelLarge = p(17), labelMedium = p(15), labelSmall = p(13),
)

@Composable
fun TemaPostits(content: @Composable () -> Unit) {
    val escuro = when (LocalPreferencias.current.tema) {
        Tema.CLARO -> false
        Tema.ESCURO -> true
        Tema.SISTEMA -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        val janela = (view.context as? Activity)?.window
        if (janela != null) WindowCompat.getInsetsController(janela, view).apply {
            isAppearanceLightStatusBars = !escuro
            isAppearanceLightNavigationBars = !escuro
        }
    }
    CompositionLocalProvider(LocalEscuro provides escuro) {
        MaterialTheme(colorScheme = if (escuro) noturnas else cores, typography = tipografia, content = content)
    }
}

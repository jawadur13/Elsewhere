package com.elsewhere.app.ui

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.elsewhere.app.R
import com.elsewhere.app.core.SkyPhase

/** The whole app takes its colours from the sky at the chosen place. */
@Immutable
data class SkyColors(
    val top: Color, val upper: Color, val middle: Color, val low: Color,
    val disc: Color, val onTop: Color, val onSky: Color,
    val pill: Color, val onPill: Color,
    val sheet: Color, val onSheet: Color, val onSheetMuted: Color, val line: Color,
    val chip: Color, val field: Color, val fieldLine: Color,
    val action: Color, val onAction: Color, val error: Color,
)

private val Ink = Color(0xFF0D2A40)
private val Night = Color(0xFF06121F)
private val Moon = Color(0xFFFFF1CF)
private val Mist = Color(0xFFEAF3F8)

private val Day = SkyColors(
    top = Color(0xFF8CCBEA), upper = Color(0xFFA9D9F0), middle = Color(0xFFC6E6F5), low = Color(0xFFE2F2F8),
    disc = Color(0xFFFFC83D), onTop = Ink, onSky = Ink,
    pill = Color(0xFFFFC83D), onPill = Ink,
    sheet = Color(0xFFF6FAFC), onSheet = Ink, onSheetMuted = Color(0xFF3B566A), line = Color(0xFFD3E2EA),
    chip = Color(0xFFDDEBF2), field = Color.White, fieldLine = Color(0xFF7D9DB0),
    action = Ink, onAction = Color.White, error = Color(0xFFB3261E),
)

private val Dusk = SkyColors(
    top = Color(0xFF123B61), upper = Color(0xFF2F6E93), middle = Color(0xFFF29C78), low = Color(0xFFFFCF9C),
    disc = Color(0xFFFFF4D8), onTop = Mist, onSky = Color(0xFF0A2035),
    pill = Color(0xFFFFF4D8), onPill = Color(0xFF0A2035),
    sheet = Color(0xFF0A2035), onSheet = Mist, onSheetMuted = Color(0xFFA9C2D3), line = Color(0xFF214059),
    chip = Color(0xFF1B3A54), field = Color(0xFF0F2B44), fieldLine = Color(0xFF6F90A6),
    action = Color(0xFFFFCF9C), onAction = Color(0xFF0A2035), error = Color(0xFFFFB4AB),
)

private val NightSky = SkyColors(
    top = Color(0xFF081A30), upper = Color(0xFF0D2946), middle = Color(0xFF143A5B), low = Color(0xFF1D4C6D),
    disc = Moon, onTop = Mist, onSky = Mist,
    pill = Moon, onPill = Night,
    sheet = Night, onSheet = Mist, onSheetMuted = Color(0xFFA9C2D3), line = Color(0xFF1D3A54),
    chip = Color(0xFF17324C), field = Color(0xFF0B1F33), fieldLine = Color(0xFF6F90A6),
    action = Moon, onAction = Night, error = Color(0xFFFFB4AB),
)

val LocalSky = staticCompositionLocalOf { Day }

@OptIn(ExperimentalTextApi::class)
private fun family(resource: Int, vararg weights: FontWeight) = FontFamily(
    weights.map { Font(resource, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight))) },
)

val Gabarito = family(R.font.gabarito, FontWeight.Bold)
private val Figtree = family(R.font.figtree, FontWeight.Medium, FontWeight.SemiBold)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Gabarito, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em),
    titleLarge = TextStyle(fontFamily = Gabarito, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
)

@Composable
private fun Color.fading(): Color = animateColorAsState(this, tween(700), label = "sky").value

@Composable
private fun SkyColors.fading() = SkyColors(
    top.fading(), upper.fading(), middle.fading(), low.fading(),
    disc.fading(), onTop.fading(), onSky.fading(),
    pill.fading(), onPill.fading(),
    sheet.fading(), onSheet.fading(), onSheetMuted.fading(), line.fading(),
    chip.fading(), field.fading(), fieldLine.fading(),
    action.fading(), onAction.fading(), error.fading(),
)

@Composable
fun SkyTheme(phase: SkyPhase, content: @Composable () -> Unit) {
    val target = when (phase) {
        SkyPhase.DAY -> Day
        SkyPhase.DUSK -> Dusk
        SkyPhase.NIGHT -> NightSky
    }
    val sky = target.fading()
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = phase == SkyPhase.DAY
            isAppearanceLightNavigationBars = phase == SkyPhase.DAY
        }
    }
    val scheme = lightColorScheme(
        primary = sky.action, onPrimary = sky.onAction,
        surface = sky.sheet, onSurface = sky.onSheet, onSurfaceVariant = sky.onSheetMuted,
        background = sky.sheet, onBackground = sky.onSheet,
        surfaceContainerHighest = sky.chip, outline = sky.fieldLine, error = sky.error,
    )
    CompositionLocalProvider(LocalSky provides sky) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}

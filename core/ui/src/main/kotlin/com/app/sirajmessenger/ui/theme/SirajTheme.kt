package com.app.sirajmessenger.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.core.ui.R
import com.app.sirajmessenger.data.model.AppThemeMode
import com.app.sirajmessenger.data.model.SirajAccentPreset

val ReadexProFamily = FontFamily(
    Font(R.font.readex_pro_semibold, FontWeight.SemiBold),
    Font(R.font.readex_pro_bold, FontWeight.Bold),
)

val IbmPlexArabicFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

@Immutable
data class SirajSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class SirajRadii(
    val chip: Dp = 12.dp,
    val input: Dp = 14.dp,
    val button: Dp = 15.dp,
    val card: Dp = 20.dp,
    val bubble: Dp = 18.dp,
    val sheet: Dp = 26.dp,
)

@Immutable
data class SirajPalette(
    val isDark: Boolean,
    val isLiquidGlass: Boolean = false,
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val glassRimTop: Color = Color.Transparent,
    val glassRimBottom: Color = Color.Transparent,
    val ambientOrbPrimary: Color = Color.Transparent,
    val ambientOrbSecondary: Color = Color.Transparent,
    val text: Color,
    val muted: Color,
    val primary: Color,
    val primaryInk: Color,
    val primarySoft: Color,
    val mint: Color,
    val mintSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val nightCard: Color,
    val nightText: Color,
    val nightMuted: Color,
    val myBubble: Color,
    val myBubbleText: Color,
    val theirBubble: Color,
)

val SirajLightPalette = SirajPalette(
    isDark = false,
    background = Color(0xFFF6F8FC),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFEEF2F8),
    border = Color(0xFFE0E7F1),
    text = Color(0xFF0F172A),
    muted = Color(0xFF5B677D),
    primary = Color(0xFF0084FF),
    primaryInk = Color(0xFFFFFFFF),
    primarySoft = Color(0x1A0084FF),
    mint = Color(0xFF16A34A),
    mintSoft = Color(0x1C16A34A),
    danger = Color(0xFFE11D48),
    dangerSoft = Color(0x1CE11D48),
    nightCard = Color(0xFF10162B),
    nightText = Color(0xFFF8FAFC),
    nightMuted = Color(0xFFA7B4CC),
    myBubble = Color(0xFF0084FF),
    myBubbleText = Color(0xFFFFFFFF),
    theirBubble = Color(0xFFEDF2F7),
)

val SirajDarkPalette = SirajPalette(
    isDark = true,
    background = Color(0xFF090C16),
    surface = Color(0xFF121728),
    elevated = Color(0xFF1A2238),
    border = Color(0xFF25304D),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    primary = Color(0xFF2E9BFF),
    primaryInk = Color(0xFFFFFFFF),
    primarySoft = Color(0x262E9BFF),
    mint = Color(0xFF34D399),
    mintSoft = Color(0x2434D399),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0x24FB7185),
    nightCard = Color(0xFF12182C),
    nightText = Color(0xFFF8FAFC),
    nightMuted = Color(0xFF9FB0CC),
    myBubble = Color(0xFF0084FF),
    myBubbleText = Color(0xFFFFFFFF),
    theirBubble = Color(0xFF182035),
)

val SirajAmoledPalette = SirajDarkPalette.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0B0E17),
    elevated = Color(0xFF141928),
    border = Color(0xFF1F263B),
    nightCard = Color(0xFF0D111E),
    theirBubble = Color(0xFF111624),
)

val SirajLiquidGlassDarkPalette = SirajPalette(
    isDark = true,
    isLiquidGlass = true,
    background = Color(0xFF050A17),
    surface = Color(0xB8111B33),
    elevated = Color(0xCC1B2848),
    border = Color(0x42D8F3FF),
    glassRimTop = Color(0x60E0F7FF),
    glassRimBottom = Color(0x2038BDF8),
    ambientOrbPrimary = Color(0x2C38BDF8),
    ambientOrbSecondary = Color(0x286366F1),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFFA1B4CE),
    primary = Color(0xFF38BDF8),
    primaryInk = Color(0xFF031424),
    primarySoft = Color(0x2C38BDF8),
    mint = Color(0xFF34D399),
    mintSoft = Color(0x2634D399),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0x26FB7185),
    nightCard = Color(0xC8111B34),
    nightText = Color(0xFFF8FAFC),
    nightMuted = Color(0xFFA5B8D4),
    myBubble = Color(0xFF0284C7),
    myBubbleText = Color(0xFFFFFFFF),
    theirBubble = Color(0xC217233E),
)

val SirajLiquidGlassLightPalette = SirajPalette(
    isDark = false,
    isLiquidGlass = true,
    background = Color(0xFFECF3FC),
    surface = Color(0xD8FFFFFF),
    elevated = Color(0xBCE2EDF9),
    border = Color(0xC8FFFFFF),
    glassRimTop = Color(0xF5FFFFFF),
    glassRimBottom = Color(0x240F172A),
    ambientOrbPrimary = Color(0x2638BDF8),
    ambientOrbSecondary = Color(0x206366F1),
    text = Color(0xFF0F172A),
    muted = Color(0xFF475569),
    primary = Color(0xFF0077E6),
    primaryInk = Color(0xFFFFFFFF),
    primarySoft = Color(0x1E0077E6),
    mint = Color(0xFF15803D),
    mintSoft = Color(0x1C15803D),
    danger = Color(0xFFE11D48),
    dangerSoft = Color(0x1CE11D48),
    nightCard = Color(0xE810182E),
    nightText = Color(0xFFF8FAFC),
    nightMuted = Color(0xFFA9B8D4),
    myBubble = Color(0xFF0077E6),
    myBubbleText = Color(0xFFFFFFFF),
    theirBubble = Color(0xE6FFFFFF),
)

fun SirajPalette.withAccent(accent: SirajAccentPreset): SirajPalette = when (accent) {
    SirajAccentPreset.AMBER -> this
    SirajAccentPreset.EMERALD -> if (isDark) {
        copy(
            primary = Color(0xFF2DD4BF),
            primaryInk = Color(0xFF06201D),
            primarySoft = Color(0x262DD4BF),
            myBubble = Color(0xFF14B8A6),
            myBubbleText = Color(0xFF051A18),
        )
    } else {
        copy(
            primary = Color(0xFF0F766E),
            primaryInk = Color(0xFFFFFFFF),
            primarySoft = Color(0x1F0F766E),
            myBubble = Color(0xFF0F766E),
            myBubbleText = Color(0xFFFFFFFF),
        )
    }
    SirajAccentPreset.COBALT -> if (isDark) {
        copy(
            primary = Color(0xFF60A5FA),
            primaryInk = Color(0xFF09162B),
            primarySoft = Color(0x2660A5FA),
            myBubble = Color(0xFF3B82F6),
            myBubbleText = Color(0xFFFFFFFF),
        )
    } else {
        copy(
            primary = Color(0xFF2563EB),
            primaryInk = Color(0xFFFFFFFF),
            primarySoft = Color(0x1F2563EB),
            myBubble = Color(0xFF1D4ED8),
            myBubbleText = Color(0xFFFFFFFF),
        )
    }
    SirajAccentPreset.ROSE -> if (isDark) {
        copy(
            primary = Color(0xFFFB7185),
            primaryInk = Color(0xFF24070D),
            primarySoft = Color(0x26FB7185),
            myBubble = Color(0xFFF43F5E),
            myBubbleText = Color(0xFFFFFFFF),
        )
    } else {
        copy(
            primary = Color(0xFFE11D48),
            primaryInk = Color(0xFFFFFFFF),
            primarySoft = Color(0x1FE11D48),
            myBubble = Color(0xFFBE123C),
            myBubbleText = Color(0xFFFFFFFF),
        )
    }
}

val LocalSirajPalette = staticCompositionLocalOf { SirajDarkPalette }
val LocalSirajSpacing = staticCompositionLocalOf { SirajSpacing() }
val LocalSirajRadii = staticCompositionLocalOf { SirajRadii() }

val SirajTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
    ),
)

@Composable
fun SirajTheme(
    themeMode: AppThemeMode,
    accentPreset: SirajAccentPreset = SirajAccentPreset.AMBER,
    isRtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val basePalette = when (themeMode) {
        AppThemeMode.LIQUID_GLASS_DARK -> SirajLiquidGlassDarkPalette
        AppThemeMode.LIQUID_GLASS_LIGHT -> SirajLiquidGlassLightPalette
        AppThemeMode.LIGHT -> SirajLightPalette
        AppThemeMode.DARK -> SirajDarkPalette
        AppThemeMode.AMOLED -> SirajAmoledPalette
    }
    val rawPalette = basePalette.withAccent(accentPreset)
    val animSpec = tween<Color>(durationMillis = 260)
    val animBg by animateColorAsState(rawPalette.background, animSpec, label = "rebornBg")
    val animSurface by animateColorAsState(rawPalette.surface, animSpec, label = "rebornSurface")
    val animElevated by animateColorAsState(rawPalette.elevated, animSpec, label = "rebornElevated")
    val animBorder by animateColorAsState(rawPalette.border, animSpec, label = "rebornBorder")
    val animText by animateColorAsState(rawPalette.text, animSpec, label = "rebornText")
    val animMuted by animateColorAsState(rawPalette.muted, animSpec, label = "rebornMuted")
    val animPrimary by animateColorAsState(rawPalette.primary, animSpec, label = "rebornPrimary")
    val palette = rawPalette.copy(
        background = animBg,
        surface = animSurface,
        elevated = animElevated,
        border = animBorder,
        text = animText,
        muted = animMuted,
        primary = animPrimary,
    )

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.primaryInk,
            secondary = palette.mint,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.elevated,
            onSurfaceVariant = palette.muted,
            outline = palette.border,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.primaryInk,
            secondary = palette.mint,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.elevated,
            onSurfaceVariant = palette.muted,
            outline = palette.border,
            error = palette.danger,
        )
    }

    CompositionLocalProvider(
        LocalSirajPalette provides palette,
        LocalSirajSpacing provides SirajSpacing(),
        LocalSirajRadii provides SirajRadii(),
        LocalSirajStrings provides if (isRtl) ArabicSirajStrings else EnglishSirajStrings,
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SirajTypography,
            content = content,
        )
    }
}

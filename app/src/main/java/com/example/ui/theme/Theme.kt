package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class FlowbornColors(
    val ink: Color = Ink,
    val inkRaised: Color = InkRaised,
    val inkCard: Color = InkCard,
    val inkCardHover: Color = InkCardHover,
    val inkBorder: Color = InkBorder,
    val mist: Color = Mist,
    val mistMuted: Color = MistMuted,
    val mistDim: Color = MistDim,
    val accent: Color = Lavender,
    val accentDark: Color = LavenderDeep,
    val accentGlow: Color = LavenderGlow,
    val coral: Color = Coral,
    val amber: Color = Amber,
    val sky: Color = Sky,
    val success: Color = SuccessDark,
    val isLight: Boolean = false,
)

val LocalFlowbornColors = staticCompositionLocalOf { FlowbornColors() }

val FlowbornShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FlowbornTheme(
    themeMode: ThemeMode = ThemeMode.FLOWBORN_DARK,
    accentPreset: AccentPreset = AccentPreset.LAVENDER,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isLight = themeMode == ThemeMode.LIGHT
    val dynamicScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
    } else {
        null
    }

    val accentColor = when {
        dynamicScheme != null -> dynamicScheme.primary
        isLight -> accentPreset.lightAccent
        else -> accentPreset.darkAccent
    }
    val accentGlow = if (dynamicScheme != null) {
        dynamicScheme.primaryContainer
    } else {
        accentColor.copy(alpha = if (isLight) 0.14f else 0.20f)
    }
    val accentDark = if (dynamicScheme != null) {
        dynamicScheme.primary
    } else {
        when {
            accentPreset == AccentPreset.LAVENDER && !isLight -> LavenderDeep
            accentPreset == AccentPreset.MINT && !isLight -> MintDark
            else -> accentColor
        }
    }

    val customColors = when {
        themeMode == ThemeMode.AMOLED -> FlowbornColors(
            ink = AmoledBlack,
            inkRaised = AmoledRaised,
            inkCard = AmoledCard,
            inkCardHover = InkCard,
            inkBorder = Color(0xFF1D2733),
            mist = Mist,
            mistMuted = MistMuted,
            mistDim = MistDim,
            accent = accentColor,
            accentDark = accentDark,
            accentGlow = accentGlow,
            coral = Coral,
            amber = Amber,
            sky = Sky,
            success = SuccessDark,
            isLight = false,
        )
        dynamicScheme != null -> FlowbornColors(
            ink = dynamicScheme.background,
            inkRaised = dynamicScheme.surface,
            inkCard = dynamicScheme.surfaceVariant,
            inkCardHover = dynamicScheme.surfaceContainerHigh,
            inkBorder = dynamicScheme.outlineVariant,
            mist = dynamicScheme.onBackground,
            mistMuted = dynamicScheme.onSurfaceVariant,
            mistDim = dynamicScheme.outline,
            accent = dynamicScheme.primary,
            accentDark = dynamicScheme.primary,
            accentGlow = dynamicScheme.primaryContainer,
            coral = dynamicScheme.error,
            amber = if (isLight) Color(0xFFB45309) else Amber,
            sky = if (isLight) Color(0xFF1D4ED8) else Sky,
            success = if (isLight) SuccessLight else SuccessDark,
            isLight = isLight,
        )
        isLight -> FlowbornColors(
            ink = CloudBg,
            inkRaised = CloudSurface,
            inkCard = CloudCard,
            inkCardHover = Color(0xFFDDE6EF),
            inkBorder = CloudBorder,
            mist = CloudText,
            mistMuted = CloudTextMuted,
            mistDim = Color(0xFF7B8C9E),
            accent = accentColor,
            accentDark = accentDark,
            accentGlow = accentGlow,
            coral = Color(0xFFC24333),
            amber = Color(0xFFB45309),
            sky = Color(0xFF1D4ED8),
            success = SuccessLight,
            isLight = true,
        )
        else -> FlowbornColors(
            accent = accentColor,
            accentDark = accentDark,
            accentGlow = accentGlow,
            coral = Coral,
            amber = Amber,
            sky = Sky,
            success = SuccessDark,
            isLight = false,
        )
    }

    val colorScheme: ColorScheme = if (isLight) {
        lightColorScheme(
            primary = customColors.accent,
            onPrimary = Color.White,
            primaryContainer = customColors.accentGlow,
            onPrimaryContainer = customColors.ink,
            secondary = customColors.sky,
            tertiary = customColors.amber,
            background = customColors.ink,
            onBackground = customColors.mist,
            surface = customColors.inkRaised,
            onSurface = customColors.mist,
            surfaceVariant = customColors.inkCard,
            onSurfaceVariant = customColors.mistMuted,
            outline = customColors.inkBorder,
            error = customColors.coral,
            onError = Color.White,
        )
    } else {
        darkColorScheme(
            primary = customColors.accent,
            onPrimary = customColors.ink,
            primaryContainer = customColors.accentGlow,
            onPrimaryContainer = customColors.accent,
            secondary = customColors.sky,
            onSecondary = customColors.ink,
            tertiary = customColors.amber,
            onTertiary = customColors.ink,
            background = customColors.ink,
            onBackground = customColors.mist,
            surface = customColors.inkRaised,
            onSurface = customColors.mist,
            surfaceVariant = customColors.inkCard,
            onSurfaceVariant = customColors.mistMuted,
            outline = customColors.inkBorder,
            error = customColors.coral,
            onError = customColors.ink,
        )
    }.copy(
        surfaceContainerLowest = customColors.ink,
        surfaceContainerLow = customColors.inkRaised,
        surfaceContainer = customColors.inkRaised,
        surfaceContainerHigh = customColors.inkCard,
        surfaceContainerHighest = customColors.inkCardHover,
    )

    CompositionLocalProvider(LocalFlowbornColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FlowbornTypography,
            shapes = FlowbornShapes,
            content = content,
        )
    }
}

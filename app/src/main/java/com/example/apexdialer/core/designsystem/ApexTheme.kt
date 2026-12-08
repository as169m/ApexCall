package com.example.apexdialer.core.designsystem

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.datastore.AppThemeMode

object ApexColors {
    val Primary = Color(0xFF2563EB)
    val Secondary = Color(0xFF7C3AED)
    val BackgroundDark = Color(0xFF0B1120)
    val SurfaceDark = Color(0xFF111827)
    val ElevatedDark = Color(0xFF1E293B)
    val BackgroundAmoled = Color(0xFF000000)
    val SurfaceAmoled = Color(0xFF090D16)
    val TextPrimaryDark = Color(0xFFF8FAFC)
    val TextSecondaryDark = Color(0xFF94A3B8)
    val AnswerGreen = Color(0xFF22C55E)
    val DeclineRed = Color(0xFFEF4444)
    val WarningAmber = Color(0xFFF59E0B)
    val CyanAccent = Color(0xFF06B6D4)
    val GoldAccent = Color(0xFFFBBF24)

    val BackgroundLight = Color(0xFFF8FAFC)
    val SurfaceLight = Color(0xFFFFFFFF)
    val ElevatedLight = Color(0xFFF1F5F9)
    val TextPrimaryLight = Color(0xFF0F172A)
    val TextSecondaryLight = Color(0xFF475569)
}

val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

fun buildApexTypography(largeText: Boolean): Typography {
    val scale = if (largeText) 1.15f else 1.0f
    return Typography(
        displayLarge = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (42f * scale).sp,
            lineHeight = (48f * scale).sp,
            letterSpacing = (-0.5).sp
        ),
        displaySmall = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (30f * scale).sp,
            lineHeight = (36f * scale).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24f * scale).sp,
            lineHeight = (30f * scale).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * scale).sp,
            lineHeight = (26f * scale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * scale).sp,
            lineHeight = (24f * scale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = BodyFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scale).sp,
            lineHeight = (22f * scale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = BodyFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (22f * scale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = BodyFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * scale).sp,
            lineHeight = (19f * scale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = BodyFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * scale).sp,
            lineHeight = (18f * scale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = BodyFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11.5f * scale).sp,
            lineHeight = (16f * scale).sp
        ),
        labelSmall = TextStyle(
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            lineHeight = (14f * scale).sp
        )
    )
}

fun parseHexColor(hex: String?, fallback: Color = ApexColors.Primary): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}

fun contrastTextFor(background: Color): Color {
    return if (background.luminance() > 0.55f) ApexColors.TextPrimaryLight else ApexColors.TextPrimaryDark
}

@DrawableRes
fun resolveWallpaperDrawableId(resName: String?): Int? = when (resName) {
    ApexSeedData.WALLPAPER_AURORA -> R.drawable.img_wallpaper_aurora_1796680388513
    ApexSeedData.WALLPAPER_CYBERPUNK -> R.drawable.img_wallpaper_cyberpunk_1796680388993
    ApexSeedData.WALLPAPER_ROYAL_GOLD -> R.drawable.img_wallpaper_royal_gold_1796680388906
    ApexSeedData.WALLPAPER_FOREST -> R.drawable.img_wallpaper_forest_mist_1796680391512
    else -> null
}

@Composable
fun ApexDialerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    useDynamicColor: Boolean = false,
    customAccentHex: String = "#2563EB",
    largeText: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
        AppThemeMode.SYSTEM -> systemDark
    }
    val accent = parseHexColor(customAccentHex, ApexColors.Primary)
    val context = LocalContext.current

    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        themeMode == AppThemeMode.AMOLED -> darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFDBEAFE),
            secondary = ApexColors.Secondary,
            onSecondary = Color.White,
            secondaryContainer = ApexColors.Secondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFEDE9FE),
            background = ApexColors.BackgroundAmoled,
            onBackground = ApexColors.TextPrimaryDark,
            surface = ApexColors.SurfaceAmoled,
            onSurface = ApexColors.TextPrimaryDark,
            surfaceVariant = Color(0xFF131A26),
            onSurfaceVariant = ApexColors.TextSecondaryDark,
            outline = Color(0xFF243045),
            error = ApexColors.DeclineRed,
            onError = Color.White
        )
        useDark -> darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFDBEAFE),
            secondary = ApexColors.Secondary,
            onSecondary = Color.White,
            secondaryContainer = ApexColors.Secondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFEDE9FE),
            background = ApexColors.BackgroundDark,
            onBackground = ApexColors.TextPrimaryDark,
            surface = ApexColors.SurfaceDark,
            onSurface = ApexColors.TextPrimaryDark,
            surfaceVariant = ApexColors.ElevatedDark,
            onSurfaceVariant = ApexColors.TextSecondaryDark,
            outline = Color(0xFF2B394F),
            error = ApexColors.DeclineRed,
            onError = Color.White
        )
        else -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = accent,
            secondary = ApexColors.Secondary,
            onSecondary = Color.White,
            secondaryContainer = ApexColors.Secondary.copy(alpha = 0.14f),
            onSecondaryContainer = ApexColors.Secondary,
            background = ApexColors.BackgroundLight,
            onBackground = ApexColors.TextPrimaryLight,
            surface = ApexColors.SurfaceLight,
            onSurface = ApexColors.TextPrimaryLight,
            surfaceVariant = ApexColors.ElevatedLight,
            onSurfaceVariant = ApexColors.TextSecondaryLight,
            outline = Color(0xFFCBD5E1),
            error = ApexColors.DeclineRed,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildApexTypography(largeText),
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp)
        ),
        content = content
    )
}

@Composable
fun ApexSurfaceCard(
    modifier: Modifier = Modifier,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(
        width = 1.dp,
        color = (accentGlow ?: MaterialTheme.colorScheme.outline).copy(alpha = if (accentGlow != null) 0.42f else 0.55f)
    )
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = border
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = border
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun ContactMonogramAvatar(
    name: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    sizeDp: Int = 46,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(' ')
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "#" }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(accentColor.copy(alpha = 0.9f), ApexColors.Secondary.copy(alpha = 0.85f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

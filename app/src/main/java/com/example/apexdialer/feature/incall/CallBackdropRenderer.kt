package com.example.apexdialer.feature.incall

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.apexdialer.core.database.entities.CallThemeEntity
import com.example.apexdialer.core.database.entities.WallpaperAssetEntity
import com.example.apexdialer.core.designsystem.ApexColors
import com.example.apexdialer.core.designsystem.parseHexColor
import com.example.apexdialer.core.designsystem.resolveWallpaperDrawableId
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CallBackdropRenderer(
    theme: CallThemeEntity,
    wallpaperOverride: WallpaperAssetEntity? = null,
    callerPhotoUri: String? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val startColor = parseHexColor(wallpaperOverride?.colorStartHex ?: theme.backgroundStartHex, ApexColors.BackgroundDark)
    val endColor = parseHexColor(wallpaperOverride?.colorEndHex ?: theme.backgroundEndHex, Color(0xFF1E1B4B))
    val primary = parseHexColor(theme.primaryColorHex, ApexColors.Primary)
    val secondary = parseHexColor(theme.secondaryColorHex, ApexColors.Secondary)

    val blurDp = (wallpaperOverride?.blurDp ?: theme.blurRadiusDp).coerceIn(0f, 28f)
    val dimAlpha = (wallpaperOverride?.overlayOpacity ?: theme.dimOverlayAlpha).coerceIn(0.05f, 0.85f)
    val zoom = wallpaperOverride?.zoom ?: 1f
    val panX = wallpaperOverride?.panX ?: 0f
    val panY = wallpaperOverride?.panY ?: 0f
    val rotation = wallpaperOverride?.rotationDeg ?: 0f
    val flipX = if (wallpaperOverride?.flipHorizontal == true) -1f else 1f
    val brightness = wallpaperOverride?.brightness ?: 1f
    val saturation = wallpaperOverride?.saturation ?: 1f

    val contentScale = when (wallpaperOverride?.scaleMode) {
        "FIT" -> ContentScale.Fit
        "STRETCH" -> ContentScale.FillBounds
        "ORIGINAL" -> ContentScale.Inside
        else -> ContentScale.Crop
    }

    val colorFilter = if (brightness != 1f || saturation != 1f) {
        val matrix = ColorMatrix().apply {
            setToSaturation(saturation)
            val b = (brightness - 1f) * 80f
            val scaleMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, b,
                    0f, 1f, 0f, 0f, b,
                    0f, 0f, 1f, 0f, b,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            timesAssign(scaleMatrix)
        }
        ColorFilter.colorMatrix(matrix)
    } else null

    val infiniteTransition = rememberInfiniteTransition(label = "backdrop_anim")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else (2f * Math.PI.toFloat()),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
    ) {
        val imageModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoom * flipX
                scaleY = zoom
                translationX = panX
                translationY = panY
                rotationZ = rotation
            }
            .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)

        val filePath = wallpaperOverride?.filePath ?: theme.wallpaperFilePath
        val drawableRes = resolveWallpaperDrawableId(wallpaperOverride?.drawableName ?: theme.wallpaperResName)

        when {
            theme.avatarShape == "FULL_BLEED" && !callerPhotoUri.isNullOrBlank() -> {
                AsyncImage(
                    model = callerPhotoUri,
                    contentDescription = "Caller background photo",
                    contentScale = contentScale,
                    colorFilter = colorFilter,
                    modifier = imageModifier
                )
            }
            !filePath.isNullOrBlank() && File(filePath).exists() -> {
                AsyncImage(
                    model = File(filePath),
                    contentDescription = "Custom call wallpaper",
                    contentScale = contentScale,
                    colorFilter = colorFilter,
                    modifier = imageModifier
                )
            }
            drawableRes != null && (wallpaperOverride?.sourceType != "GRADIENT" && wallpaperOverride?.sourceType != "ANIMATED") -> {
                Image(
                    painter = painterResource(drawableRes),
                    contentDescription = "Call screen wallpaper",
                    contentScale = contentScale,
                    colorFilter = colorFilter,
                    modifier = imageModifier
                )
            }
        }

        // Procedural ambient animations (Particles, Aurora Waves, Pulse Rings, HUD Scan)
        val effectiveAnim = if (wallpaperOverride?.sourceType == "ANIMATED") "PARTICLES" else theme.animationStyle
        if (!reducedMotion && effectiveAnim != "NONE") {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (effectiveAnim) {
                    "PULSE_RINGS" -> {
                        val center = Offset(w * 0.5f, h * 0.30f)
                        for (i in 0..2) {
                            val t = ((animPhase / (2f * Math.PI.toFloat())) + i * 0.33f) % 1f
                            drawCircle(
                                color = primary.copy(alpha = (1f - t) * 0.25f),
                                radius = (w * 0.16f) + t * (w * 0.38f),
                                center = center,
                                style = Stroke(width = 3f)
                            )
                        }
                    }
                    "AURORA_FLOW" -> {
                        val cx1 = w * (0.35f + 0.18f * cos(animPhase))
                        val cy1 = h * (0.28f + 0.08f * sin(animPhase))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(primary.copy(alpha = 0.35f), Color.Transparent),
                                center = Offset(cx1, cy1),
                                radius = w * 0.65f
                            ),
                            radius = w * 0.65f,
                            center = Offset(cx1, cy1)
                        )
                        val cx2 = w * (0.68f + 0.15f * sin(animPhase))
                        val cy2 = h * (0.62f + 0.08f * cos(animPhase))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(secondary.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(cx2, cy2),
                                radius = w * 0.6f
                            ),
                            radius = w * 0.6f,
                            center = Offset(cx2, cy2)
                        )
                    }
                    "PARTICLES" -> {
                        for (i in 0 until 28) {
                            val px = ((i * 73 % 100) / 100f) * w
                            val py = (((i * 41 % 100) / 100f + animPhase / (6f * Math.PI.toFloat())) % 1f) * h
                            val r = (3f + (i % 5) * 1.5f)
                            drawCircle(
                                color = (if (i % 2 == 0) primary else secondary).copy(alpha = 0.38f),
                                radius = r,
                                center = Offset(px, py)
                            )
                        }
                    }
                    "HUD_SCAN" -> {
                        val scanY = ((animPhase / (2f * Math.PI.toFloat())) % 1f) * h
                        drawLine(
                            color = primary.copy(alpha = 0.45f),
                            start = Offset(0f, scanY),
                            end = Offset(w, scanY),
                            strokeWidth = 3f
                        )
                        drawCircle(
                            color = primary.copy(alpha = 0.22f),
                            radius = w * 0.36f,
                            center = Offset(w * 0.5f, h * 0.30f),
                            style = Stroke(width = 2f)
                        )
                    }
                }
            }
        }

        // Contrast-safe readable scrim (ensures caller name & call controls are ALWAYS legible)
        val scrimColor = if (theme.textPrimaryHex.equals("#0F172A", ignoreCase = true)) {
            Color.White.copy(alpha = dimAlpha * 0.3f)
        } else {
            Color.Black
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to scrimColor.copy(alpha = (dimAlpha + 0.16f).coerceAtMost(0.82f)),
                        0.45f to scrimColor.copy(alpha = dimAlpha * 0.65f),
                        1.0f to scrimColor.copy(alpha = (dimAlpha + 0.24f).coerceAtMost(0.88f))
                    )
                )
        )
    }
}

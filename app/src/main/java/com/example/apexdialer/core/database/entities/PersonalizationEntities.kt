package com.example.apexdialer.core.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "call_themes")
data class CallThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subtitle: String,
    val isBuiltIn: Boolean = false,
    val backgroundType: String = "GRADIENT", // GRADIENT, SOLID, DRAWABLE, FILE, ANIMATED_PARTICLES, ANIMATED_WAVES
    val wallpaperResName: String? = null,
    val wallpaperFilePath: String? = null,
    val primaryColorHex: String = "#2563EB",
    val secondaryColorHex: String = "#7C3AED",
    val backgroundStartHex: String = "#0B1120",
    val backgroundEndHex: String = "#1E1B4B",
    val textPrimaryHex: String = "#F8FAFC",
    val textSecondaryHex: String = "#94A3B8",
    val answerColorHex: String = "#22C55E",
    val declineColorHex: String = "#EF4444",
    val callerNameSizeSp: Float = 32f,
    val callerNameWeight: Int = 700,
    val callerNameVerticalBias: Float = 0.22f,
    val showPhoneNumber: Boolean = true,
    val showCategoryBadge: Boolean = true,
    val showSimBadge: Boolean = true,
    val showClock: Boolean = false,
    val avatarShape: String = "CIRCLE", // CIRCLE, SQUIRCLE, FULL_BLEED, HIDDEN
    val buttonShape: String = "CIRCLE", // CIRCLE, PILL, ROUNDED_SQUARE
    val buttonSizeDp: Float = 68f,
    val buttonOpacity: Float = 0.92f,
    val blurRadiusDp: Float = 0f,
    val dimOverlayAlpha: Float = 0.42f,
    val glassmorphismEnabled: Boolean = true,
    val animationStyle: String = "PULSE_RINGS", // PULSE_RINGS, AURORA_FLOW, PARTICLES, HUD_SCAN, NONE
    val gestureStyle: String = "VERTICAL_DRAG",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "theme_components",
    foreignKeys = [
        ForeignKey(
            entity = CallThemeEntity::class,
            parentColumns = ["id"],
            childColumns = ["themeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["themeId"])]
)
data class ThemeComponentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val themeId: String,
    val componentKey: String, // caller_name, phone_number, sim_badge, call_controls
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val isVisible: Boolean = true
)

@Entity(tableName = "wallpaper_assets")
data class WallpaperAssetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String, // Built-in, Gradient, AMOLED, Nature, Business, Animated, Gallery
    val sourceType: String, // DRAWABLE, GRADIENT, FILE, ANIMATED
    val drawableName: String? = null,
    val filePath: String? = null,
    val colorStartHex: String = "#0B1120",
    val colorEndHex: String = "#1E293B",
    val scaleMode: String = "CENTER_CROP", // FILL, FIT, CENTER_CROP, STRETCH, ORIGINAL
    val brightness: Float = 1.0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val blurDp: Float = 0f,
    val vignetteAlpha: Float = 0.35f,
    val tintHex: String? = null,
    val overlayOpacity: Float = 0.38f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallpaper_collections")
data class WallpaperCollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isRotationEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallpaper_collection_items",
    primaryKeys = ["collectionId", "wallpaperId"],
    foreignKeys = [
        ForeignKey(
            entity = WallpaperCollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WallpaperAssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["wallpaperId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["wallpaperId"])]
)
data class WallpaperCollectionItemEntity(
    val collectionId: Long,
    val wallpaperId: String
)

@Entity(tableName = "gesture_configurations")
data class GestureConfigurationEntity(
    @PrimaryKey val id: Int = 1,
    val style: String = "VERTICAL_DRAG",
    // VERTICAL_DRAG, DUAL_VERTICAL_SLIDERS, HORIZONTAL_SLIDER, IPHONE_SLIDER,
    // CLASSIC_BUTTONS, CIRCULAR_DRAG, MINIMAL_GESTURE, ACCESSIBILITY_MODE
    val invertDirection: Boolean = false,
    val activationThreshold: Float = 0.68f, // 0.45..0.90
    val velocityThresholdPx: Float = 1200f,
    val sliderSizeDp: Float = 72f,
    val verticalPositionBias: Float = 0.80f,
    val iconStyle: String = "ROUNDED", // ROUNDED, OUTLINED, FILLED
    val answerColorHex: String = "#22C55E",
    val declineColorHex: String = "#EF4444",
    val animationSpeed: Float = 1.0f, // 0.5..1.5
    val hapticIntensity: Float = 1.0f, // 0..1
    val answerHintText: String = "Swipe up to answer",
    val declineHintText: String = "Swipe down to decline"
)

@Entity(tableName = "quick_responses")
data class QuickResponseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val message: String,
    val sortOrder: Int = 0,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "sim_preferences")
data class SimPreferenceEntity(
    @PrimaryKey val accountId: String,
    val slotIndex: Int,
    val customName: String,
    val accentColorHex: String,
    val assignedThemeId: String? = null,
    val isDefaultOutgoing: Boolean = false
)

@Entity(tableName = "ringtone_preferences")
data class RingtonePreferenceEntity(
    @PrimaryKey val targetKey: String, // "GLOBAL" or normalizedNumber
    val ringtoneTitle: String,
    val ringtoneUri: String?,
    val vibrationPattern: String = "STANDARD", // STANDARD, HEARTBEAT, RAPID, GENTLE, SILENT
    val respectSystemDnd: Boolean = true
)

@Entity(tableName = "recording_metadata")
data class RecordingMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val filePath: String,
    val durationSeconds: Long,
    val consentConfirmed: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val isEncrypted: Boolean = true,
    val schemaVersion: Int = 1,
    val itemSummary: String,
    val sizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "diagnostic_logs",
    indices = [Index(value = ["createdAt"])]
)
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String, // INFO, WARN, ERROR
    val component: String,
    val sanitizedMessage: String,
    val createdAt: Long = System.currentTimeMillis()
)

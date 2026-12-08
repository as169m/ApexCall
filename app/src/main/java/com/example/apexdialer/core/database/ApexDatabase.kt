package com.example.apexdialer.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.apexdialer.core.database.dao.*
import com.example.apexdialer.core.database.entities.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Database(
    entities = [
        AppSettingEntity::class,
        ContactMetadataEntity::class,
        ContactGroupEntity::class,
        ContactGroupMemberEntity::class,
        ContactNoteEntity::class,
        ContactThemeEntity::class,
        FavoriteContactEntity::class,
        SpeedDialEntryEntity::class,
        CallMetadataEntity::class,
        CallNoteEntity::class,
        CallOutcomeEntity::class,
        CallbackReminderEntity::class,
        BusinessContactEntity::class,
        BlockedNumberEntity::class,
        SpamRecordEntity::class,
        CallRuleEntity::class,
        CallRuleConditionEntity::class,
        CallRuleActionEntity::class,
        CallRuleHistoryEntity::class,
        CallThemeEntity::class,
        ThemeComponentEntity::class,
        WallpaperAssetEntity::class,
        WallpaperCollectionEntity::class,
        WallpaperCollectionItemEntity::class,
        GestureConfigurationEntity::class,
        QuickResponseEntity::class,
        SimPreferenceEntity::class,
        RingtonePreferenceEntity::class,
        RecordingMetadataEntity::class,
        BackupHistoryEntity::class,
        DiagnosticLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun contactMetaDao(): ContactMetaDao
    abstract fun callMetaDao(): CallMetaDao
    abstract fun screeningAndRulesDao(): ScreeningAndRulesDao
    abstract fun personalizationDao(): PersonalizationDao
    abstract fun systemMetaDao(): SystemMetaDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex_dialer.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object ApexSeedData {
    const val WALLPAPER_AURORA = "img_wallpaper_aurora_1796680388513"
    const val WALLPAPER_CYBERPUNK = "img_wallpaper_cyberpunk_1796680388993"
    const val WALLPAPER_ROYAL_GOLD = "img_wallpaper_royal_gold_1796680388906"
    const val WALLPAPER_FOREST = "img_wallpaper_forest_mist_1796680391512"

    val builtInThemes: List<CallThemeEntity> = listOf(
        CallThemeEntity(
            id = "theme_midnight_amoled",
            name = "Midnight AMOLED",
            subtitle = "True OLED obsidian with electric sapphire rings",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_AURORA,
            primaryColorHex = "#2563EB",
            secondaryColorHex = "#7C3AED",
            backgroundStartHex = "#000000",
            backgroundEndHex = "#0B1120",
            dimOverlayAlpha = 0.45f,
            animationStyle = "PULSE_RINGS",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_ios_glass",
            name = "iOS-inspired Glass",
            subtitle = "Frosted translucent glass layers with crisp typography",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#38BDF8",
            secondaryColorHex = "#6366F1",
            backgroundStartHex = "#0F172A",
            backgroundEndHex = "#1E293B",
            dimOverlayAlpha = 0.28f,
            glassmorphismEnabled = true,
            animationStyle = "AURORA_FLOW",
            gestureStyle = "IPHONE_SLIDER"
        ),
        CallThemeEntity(
            id = "theme_neon_cyberpunk",
            name = "Neon Cyberpunk",
            subtitle = "Atmospheric neon skyline with cyan & magenta energy",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_CYBERPUNK,
            primaryColorHex = "#06B6D4",
            secondaryColorHex = "#EC4899",
            backgroundStartHex = "#090D1F",
            backgroundEndHex = "#1F0A2E",
            answerColorHex = "#10B981",
            declineColorHex = "#F43F5E",
            dimOverlayAlpha = 0.48f,
            animationStyle = "PARTICLES",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_full_portrait",
            name = "Full Portrait",
            subtitle = "Edge-to-edge caller photograph with soft bottom scrim",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_AURORA,
            primaryColorHex = "#3B82F6",
            secondaryColorHex = "#8B5CF6",
            avatarShape = "FULL_BLEED",
            dimOverlayAlpha = 0.35f,
            animationStyle = "NONE",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_royal_gold",
            name = "Royal Gold",
            subtitle = "Matte obsidian slate veined with brushed champagne gold",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_ROYAL_GOLD,
            primaryColorHex = "#D97706",
            secondaryColorHex = "#FBBF24",
            backgroundStartHex = "#0A0908",
            backgroundEndHex = "#1C1917",
            textPrimaryHex = "#FEF3C7",
            textSecondaryHex = "#D6D3D1",
            dimOverlayAlpha = 0.40f,
            animationStyle = "AURORA_FLOW",
            gestureStyle = "CIRCULAR_DRAG"
        ),
        CallThemeEntity(
            id = "theme_ocean_blue",
            name = "Ocean Blue",
            subtitle = "Deep pelagic currents with tranquil cerulean highlights",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#0284C7",
            secondaryColorHex = "#0EA5E9",
            backgroundStartHex = "#041629",
            backgroundEndHex = "#0C4A6E",
            dimOverlayAlpha = 0.30f,
            animationStyle = "AURORA_FLOW",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_cosmic_purple",
            name = "Cosmic Purple",
            subtitle = "Nebula ultraviolet depth with starlight particles",
            isBuiltIn = true,
            backgroundType = "ANIMATED_PARTICLES",
            primaryColorHex = "#7C3AED",
            secondaryColorHex = "#C084FC",
            backgroundStartHex = "#0F0722",
            backgroundEndHex = "#2E1065",
            dimOverlayAlpha = 0.25f,
            animationStyle = "PARTICLES",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_minimal_white",
            name = "Minimal White",
            subtitle = "Editorial daylight alabaster with ink-black contrast",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#2563EB",
            secondaryColorHex = "#4F46E5",
            backgroundStartHex = "#F8FAFC",
            backgroundEndHex = "#E2E8F0",
            textPrimaryHex = "#0F172A",
            textSecondaryHex = "#475569",
            dimOverlayAlpha = 0.05f,
            glassmorphismEnabled = false,
            animationStyle = "NONE",
            gestureStyle = "CLASSIC_BUTTONS"
        ),
        CallThemeEntity(
            id = "theme_forest_green",
            name = "Forest Green",
            subtitle = "Misty twilight pines under calm silver moonlight",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_FOREST,
            primaryColorHex = "#10B981",
            secondaryColorHex = "#059669",
            backgroundStartHex = "#041410",
            backgroundEndHex = "#064E3B",
            dimOverlayAlpha = 0.42f,
            animationStyle = "PULSE_RINGS",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_professional_business",
            name = "Professional Business",
            subtitle = "Executive slate tailored for client & vendor calls",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#2563EB",
            secondaryColorHex = "#0EA5E9",
            backgroundStartHex = "#0B1120",
            backgroundEndHex = "#1E293B",
            avatarShape = "SQUIRCLE",
            buttonShape = "ROUNDED_SQUARE",
            showClock = true,
            dimOverlayAlpha = 0.35f,
            animationStyle = "NONE",
            gestureStyle = "DUAL_VERTICAL_SLIDERS"
        ),
        CallThemeEntity(
            id = "theme_dynamic_gradient",
            name = "Dynamic Gradient",
            subtitle = "Fluid chromatic gradient shifting smoothly in real time",
            isBuiltIn = true,
            backgroundType = "ANIMATED_WAVES",
            primaryColorHex = "#4F46E5",
            secondaryColorHex = "#EC4899",
            backgroundStartHex = "#1E1B4B",
            backgroundEndHex = "#4C1D95",
            dimOverlayAlpha = 0.25f,
            animationStyle = "AURORA_FLOW",
            gestureStyle = "HORIZONTAL_SLIDER"
        ),
        CallThemeEntity(
            id = "theme_cinematic_blur",
            name = "Cinematic Blur",
            subtitle = "Soft Gaussian ambient blur highlighting caller portrait",
            isBuiltIn = true,
            backgroundType = "DRAWABLE",
            wallpaperResName = WALLPAPER_AURORA,
            primaryColorHex = "#6366F1",
            secondaryColorHex = "#A855F7",
            blurRadiusDp = 18f,
            dimOverlayAlpha = 0.40f,
            glassmorphismEnabled = true,
            animationStyle = "PULSE_RINGS",
            gestureStyle = "VERTICAL_DRAG"
        ),
        CallThemeEntity(
            id = "theme_futuristic_hud",
            name = "Futuristic HUD",
            subtitle = "Precision telemetry reticle and tabular signal display",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#06B6D4",
            secondaryColorHex = "#22D3EE",
            backgroundStartHex = "#020617",
            backgroundEndHex = "#083344",
            avatarShape = "SQUIRCLE",
            showClock = true,
            dimOverlayAlpha = 0.30f,
            animationStyle = "HUD_SCAN",
            gestureStyle = "MINIMAL_GESTURE"
        ),
        CallThemeEntity(
            id = "theme_retro_classic",
            name = "Retro Classic",
            subtitle = "Warm amber studio elegance with tactile classic buttons",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#F59E0B",
            secondaryColorHex = "#EA580C",
            backgroundStartHex = "#1C140D",
            backgroundEndHex = "#3B2314",
            textPrimaryHex = "#FFFBEB",
            textSecondaryHex = "#FDE68A",
            dimOverlayAlpha = 0.30f,
            animationStyle = "NONE",
            gestureStyle = "CLASSIC_BUTTONS"
        ),
        CallThemeEntity(
            id = "theme_luxury_black_silver",
            name = "Luxury Black & Silver",
            subtitle = "Monochrome obsidian titanium with brushed platinum accents",
            isBuiltIn = true,
            backgroundType = "GRADIENT",
            primaryColorHex = "#CBD5E1",
            secondaryColorHex = "#94A3B8",
            backgroundStartHex = "#050505",
            backgroundEndHex = "#18181B",
            textPrimaryHex = "#F8FAFC",
            textSecondaryHex = "#A1A1AA",
            dimOverlayAlpha = 0.35f,
            animationStyle = "PULSE_RINGS",
            gestureStyle = "VERTICAL_DRAG"
        )
    )

    val builtInWallpapers: List<WallpaperAssetEntity> = listOf(
        WallpaperAssetEntity(
            id = "wp_aurora_silk",
            title = "Midnight Aurora Silk",
            category = "Built-in",
            sourceType = "DRAWABLE",
            drawableName = WALLPAPER_AURORA,
            colorStartHex = "#0B1120",
            colorEndHex = "#1E1B4B"
        ),
        WallpaperAssetEntity(
            id = "wp_cyberpunk_skyline",
            title = "Neon Skyline Bokeh",
            category = "Built-in",
            sourceType = "DRAWABLE",
            drawableName = WALLPAPER_CYBERPUNK,
            colorStartHex = "#090D1F",
            colorEndHex = "#1F0A2E"
        ),
        WallpaperAssetEntity(
            id = "wp_royal_gold",
            title = "Obsidian Liquid Gold",
            category = "Business",
            sourceType = "DRAWABLE",
            drawableName = WALLPAPER_ROYAL_GOLD,
            colorStartHex = "#0A0908",
            colorEndHex = "#1C1917"
        ),
        WallpaperAssetEntity(
            id = "wp_forest_mist",
            title = "Moonlit Forest Mist",
            category = "Nature",
            sourceType = "DRAWABLE",
            drawableName = WALLPAPER_FOREST,
            colorStartHex = "#041410",
            colorEndHex = "#064E3B"
        ),
        WallpaperAssetEntity(
            id = "wp_amoled_void",
            title = "Pure AMOLED Black",
            category = "AMOLED",
            sourceType = "GRADIENT",
            colorStartHex = "#000000",
            colorEndHex = "#090D16"
        ),
        WallpaperAssetEntity(
            id = "wp_sapphire_pulse",
            title = "Sapphire Gradient",
            category = "Gradient",
            sourceType = "GRADIENT",
            colorStartHex = "#0B1120",
            colorEndHex = "#1D4ED8"
        ),
        WallpaperAssetEntity(
            id = "wp_cosmic_particles",
            title = "Starfield Particles",
            category = "Animated",
            sourceType = "ANIMATED",
            colorStartHex = "#0F0722",
            colorEndHex = "#311068"
        ),
        WallpaperAssetEntity(
            id = "wp_executive_slate",
            title = "Executive Slate",
            category = "Business",
            sourceType = "GRADIENT",
            colorStartHex = "#0F172A",
            colorEndHex = "#334155"
        )
    )

    val builtInGroups: List<ContactGroupEntity> = listOf(
        ContactGroupEntity(name = "Family", colorHex = "#22C55E", iconName = "home", assignedThemeId = "theme_forest_green", isBuiltIn = true),
        ContactGroupEntity(name = "Friends", colorHex = "#38BDF8", iconName = "people", assignedThemeId = "theme_ocean_blue", isBuiltIn = true),
        ContactGroupEntity(name = "Office", colorHex = "#6366F1", iconName = "work", assignedThemeId = "theme_professional_business", isBuiltIn = true),
        ContactGroupEntity(name = "Clients", colorHex = "#2563EB", iconName = "briefcase", assignedThemeId = "theme_professional_business", isBuiltIn = true),
        ContactGroupEntity(name = "Business", colorHex = "#7C3AED", iconName = "business", assignedThemeId = "theme_royal_gold", isBuiltIn = true),
        ContactGroupEntity(name = "Vendors", colorHex = "#F59E0B", iconName = "store", assignedThemeId = "theme_retro_classic", isBuiltIn = true),
        ContactGroupEntity(name = "VIP Contacts", colorHex = "#FBBF24", iconName = "star", assignedThemeId = "theme_royal_gold", isBuiltIn = true),
        ContactGroupEntity(name = "Unknown Callers", colorHex = "#64748B", iconName = "help", assignedThemeId = "theme_midnight_amoled", isBuiltIn = true)
    )

    val defaultQuickResponses: List<QuickResponseEntity> = listOf(
        QuickResponseEntity(message = "I am busy right now.", sortOrder = 0, isBuiltIn = true),
        QuickResponseEntity(message = "I will call you back shortly.", sortOrder = 1, isBuiltIn = true),
        QuickResponseEntity(message = "I am in a meeting.", sortOrder = 2, isBuiltIn = true),
        QuickResponseEntity(message = "Please send me a message.", sortOrder = 3, isBuiltIn = true),
        QuickResponseEntity(message = "I am driving.", sortOrder = 4, isBuiltIn = true),
        QuickResponseEntity(message = "I will contact you later.", sortOrder = 5, isBuiltIn = true)
    )

    val defaultRules: List<CallRuleEntity> = listOf(
        CallRuleEntity(
            name = "Allow Family Always",
            description = "Ensure Family contacts bypass quiet hours and screening.",
            priority = 1,
            isEnabled = true,
            conditionSummary = "Group = Family",
            actionSummary = "Allow call immediately",
            conditionType = "CONTACT_GROUP",
            conditionValue = "Family",
            actionType = "ALLOW"
        ),
        CallRuleEntity(
            name = "Silence Unknown After Hours",
            description = "Silence unknown callers outside 09:00–19:00 business hours.",
            priority = 5,
            isEnabled = false,
            conditionSummary = "Unknown caller & 19:00–09:00",
            actionSummary = "Silence ringer",
            conditionType = "TIME_WINDOW",
            conditionValue = "19:00-09:00",
            actionType = "SILENCE"
        ),
        CallRuleEntity(
            name = "Executive Theme for Clients",
            description = "Automatically apply Professional Business call screen to Client contacts.",
            priority = 8,
            isEnabled = true,
            conditionSummary = "Group = Clients",
            actionSummary = "Apply Professional Business theme",
            conditionType = "CONTACT_GROUP",
            conditionValue = "Clients",
            actionType = "APPLY_THEME",
            actionValue = "theme_professional_business"
        )
    )

    suspend fun ensureSeeded(db: ApexDatabase) = withContext(Dispatchers.IO) {
        val pDao = db.personalizationDao()
        if (pDao.getAllThemesSync().isEmpty()) {
            pDao.upsertThemes(builtInThemes)
            pDao.upsertWallpapers(builtInWallpapers)
            pDao.upsertGestureConfig(GestureConfigurationEntity())
            defaultQuickResponses.forEach { pDao.upsertQuickResponse(it) }
        }
        val cDao = db.contactMetaDao()
        if (cDao.getAllGroupsSync().isEmpty()) {
            builtInGroups.forEach { cDao.upsertGroup(it) }
        }
        val rDao = db.screeningAndRulesDao()
        if (rDao.getEnabledRulesSync().isEmpty()) {
            defaultRules.forEach { rDao.upsertCallRule(it) }
        }
    }
}

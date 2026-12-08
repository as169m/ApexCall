package com.example.apexdialer.feature.studios

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.contacts.DeviceContact
import com.example.apexdialer.core.database.entities.*
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.core.security.EncryptedBackupEngine
import com.example.apexdialer.feature.incall.CallBackdropRenderer
import com.example.apexdialer.feature.incall.GestureStyleType
import com.example.apexdialer.feature.incall.IncomingCallGestureControl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallThemeGalleryScreen(
    themes: List<CallThemeEntity>,
    activeGlobalThemeId: String,
    onBack: () -> Unit,
    onApplyGlobal: (String) -> Unit,
    onEditTheme: (String) -> Unit,
    onDuplicateTheme: (CallThemeEntity) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onOpenSimulator: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var exportedNotice by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Themes (${themes.size})") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onOpenSimulator) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = "Launch Simulator")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEditTheme("new") },
                icon = { Icon(Icons.Rounded.Brush, null) },
                text = { Text("Theme Designer") }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (exportedNotice != null) {
                Surface(
                    color = ApexColors.AnswerGreen.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(exportedNotice!!, modifier = Modifier.padding(10.dp), color = ApexColors.AnswerGreen, style = MaterialTheme.typography.labelMedium)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(164.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(themes, key = { it.id }) { theme ->
                    val isActive = theme.id == activeGlobalThemeId
                    Surface(
                        onClick = { onApplyGlobal(theme.id) },
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) ApexColors.AnswerGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .height(236.dp)
                            .testTag("theme_card_${theme.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            CallBackdropRenderer(theme = theme, reducedMotion = true)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    if (isActive) {
                                        StatusPillBadge("Active", ApexColors.AnswerGreen)
                                    } else {
                                        StatusPillBadge(GestureStyleType.fromKey(theme.gestureStyle).displayName.take(10), Color.White)
                                    }
                                    IconButton(
                                        onClick = { onEditTheme(theme.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Customize ${theme.name}", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }

                                Column {
                                    Text(theme.name, style = MaterialTheme.typography.titleMedium, color = parseHexColor(theme.textPrimaryHex, Color.White), fontWeight = FontWeight.Bold)
                                    Text(theme.subtitle, style = MaterialTheme.typography.labelSmall, color = parseHexColor(theme.textSecondaryHex, Color.LightGray), maxLines = 2)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { onDuplicateTheme(theme) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                val json = EncryptedBackupEngine.exportThemeJson(
                                                    theme.id, theme.name, theme.primaryColorHex, theme.secondaryColorHex,
                                                    theme.backgroundStartHex, theme.backgroundEndHex, theme.gestureStyle,
                                                    theme.dimOverlayAlpha, theme.blurRadiusDp
                                                )
                                                clipboard.setText(AnnotatedString(json))
                                                exportedNotice = "Exported '${theme.name}' JSON (sanitized, no personal photos) to clipboard"
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.IosShare, contentDescription = "Export theme JSON", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                        if (!theme.isBuiltIn) {
                                            IconButton(onClick = { onDeleteCustomTheme(theme.id) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete custom theme", tint = ApexColors.DeclineRed, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallThemeDesignerScreen(
    baseTheme: CallThemeEntity,
    onBack: () -> Unit,
    onSaveTheme: (CallThemeEntity, Boolean) -> Unit
) {
    var draft by remember(baseTheme) { mutableStateOf(baseTheme) }
    val accents = listOf("#2563EB", "#7C3AED", "#22C55E", "#06B6D4", "#D97706", "#EC4899", "#F8FAFC")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Theme Designer") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    TextButton(onClick = { draft = baseTheme }) { Text("Reset") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            // Live Mini Preview
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    CallBackdropRenderer(theme = draft)
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (draft.showSimBadge) StatusPillBadge("SIM 1", parseHexColor(draft.primaryColorHex))
                            if (draft.showCategoryBadge) StatusPillBadge("VIP", parseHexColor(draft.secondaryColorHex))
                            if (draft.showClock) StatusPillBadge("14:30", Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Elena Vance",
                                fontSize = (draft.callerNameSizeSp * 0.8f).dp.value.let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) },
                                fontWeight = if (draft.callerNameWeight >= 700) FontWeight.Bold else FontWeight.Medium,
                                color = parseHexColor(draft.textPrimaryHex, Color.White)
                            )
                            if (draft.showPhoneNumber) {
                                Text("+1 (415) 890-3341", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = parseHexColor(draft.textSecondaryHex, Color.LightGray))
                            }
                        }
                        StatusPillBadge("Gesture: ${GestureStyleType.fromKey(draft.gestureStyle).displayName}", ApexColors.AnswerGreen)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("Theme Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accents) { hex ->
                        FilterChip(
                            selected = draft.primaryColorHex.equals(hex, ignoreCase = true),
                            onClick = { draft = draft.copy(primaryColorHex = hex) },
                            label = { Text(hex) }
                        )
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Caller Name Size: ${draft.callerNameSizeSp.toInt()}sp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.callerNameSizeSp, onValueChange = { draft = draft.copy(callerNameSizeSp = it) }, valueRange = 22f..42f)

                    Text("Dim Overlay: ${(draft.dimOverlayAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.dimOverlayAlpha, onValueChange = { draft = draft.copy(dimOverlayAlpha = it) }, valueRange = 0.08f..0.80f)

                    Text("Background Blur: ${draft.blurRadiusDp.toInt()}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.blurRadiusDp, onValueChange = { draft = draft.copy(blurRadiusDp = it) }, valueRange = 0f..24f)

                    Text("Button Size: ${draft.buttonSizeDp.toInt()}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.buttonSizeDp, onValueChange = { draft = draft.copy(buttonSizeDp = it) }, valueRange = 56f..84f)
                }
            }

            item {
                ApexSurfaceCard {
                    SwitchRow("Show Phone Number", draft.showPhoneNumber) { draft = draft.copy(showPhoneNumber = it) }
                    SwitchRow("Show Category Badge", draft.showCategoryBadge) { draft = draft.copy(showCategoryBadge = it) }
                    SwitchRow("Show SIM Indicator", draft.showSimBadge) { draft = draft.copy(showSimBadge = it) }
                    SwitchRow("Show Clock on Call Screen", draft.showClock) { draft = draft.copy(showClock = it) }
                    SwitchRow("Glassmorphism Control Panel", draft.glassmorphismEnabled) { draft = draft.copy(glassmorphismEnabled = it) }
                }
            }

            item {
                Text("Animation Style", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("PULSE_RINGS", "AURORA_FLOW", "PARTICLES", "HUD_SCAN", "NONE")) { anim ->
                        FilterChip(selected = draft.animationStyle == anim, onClick = { draft = draft.copy(animationStyle = anim) }, label = { Text(anim) })
                    }
                }
            }

            item {
                Text("Default Gesture for Theme", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GestureStyleType.entries) { g ->
                        FilterChip(selected = draft.gestureStyle == g.key, onClick = { draft = draft.copy(gestureStyle = g.key) }, label = { Text(g.displayName) })
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSaveTheme(draft.copy(id = "custom_${System.currentTimeMillis()}", isBuiltIn = false), false) },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Save Custom") }
                    Button(
                        onClick = {
                            val finalId = if (draft.isBuiltIn) "custom_${System.currentTimeMillis()}" else draft.id
                            onSaveTheme(draft.copy(id = finalId, isBuiltIn = false), true)
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Save & Apply Globally") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperStudioScreen(
    wallpapers: List<WallpaperAssetEntity>,
    activeWallpaperId: String,
    randomRotation: Boolean,
    onBack: () -> Unit,
    onToggleRotation: (Boolean) -> Unit,
    onSelectWallpaper: (WallpaperAssetEntity) -> Unit,
    onSaveEditedWallpaper: (WallpaperAssetEntity) -> Unit,
    onImportPhotoUri: (android.net.Uri) -> Unit
) {
    var editing by remember { mutableStateOf<WallpaperAssetEntity?>(null) }
    var category by remember { mutableStateOf("All") }

    // Play-Policy Compliant Android Photo Picker (ZERO broad storage permissions!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportPhotoUri(uri) }

    if (editing != null) {
        var wp by remember(editing) { mutableStateOf(editing!!) }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Wallpaper Editor") },
                    navigationIcon = { IconButton(onClick = { editing = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(24.dp))) {
                        CallBackdropRenderer(
                            theme = CallThemeEntity(id = "preview", name = "Preview", subtitle = ""),
                            wallpaperOverride = wp
                        )
                        Column(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Caller Name Preview", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text("+1 (415) 890-3341", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
                item {
                    ApexSurfaceCard {
                        Text("Zoom: ${"%.2f".format(wp.zoom)}x", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.zoom, onValueChange = { wp = wp.copy(zoom = it) }, valueRange = 1f..2.2f)
                        Text("Pan Vertical: ${wp.panY.toInt()}px", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.panY, onValueChange = { wp = wp.copy(panY = it) }, valueRange = -180f..180f)
                        Text("Brightness: ${(wp.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.brightness, onValueChange = { wp = wp.copy(brightness = it) }, valueRange = 0.5f..1.5f)
                        Text("Saturation: ${(wp.saturation * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.saturation, onValueChange = { wp = wp.copy(saturation = it) }, valueRange = 0f..1.8f)
                        Text("Blur: ${wp.blurDp.toInt()}dp", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.blurDp, onValueChange = { wp = wp.copy(blurDp = it) }, valueRange = 0f..24f)
                        Text("Overlay Dimming: ${(wp.overlayOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = wp.overlayOpacity, onValueChange = { wp = wp.copy(overlayOpacity = it) }, valueRange = 0.1f..0.8f)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { wp = wp.copy(rotationDeg = (wp.rotationDeg + 90f) % 360f) }) { Text("Rotate 90°") }
                            OutlinedButton(onClick = { wp = wp.copy(flipHorizontal = !wp.flipHorizontal) }) { Text("Flip") }
                        }
                    }
                }
                item {
                    Text("Scaling Mode", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("CENTER_CROP", "FILL", "FIT", "STRETCH", "ORIGINAL")) { mode ->
                            FilterChip(selected = wp.scaleMode == mode, onClick = { wp = wp.copy(scaleMode = mode) }, label = { Text(mode) })
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            onSaveEditedWallpaper(wp)
                            onSelectWallpaper(wp)
                            editing = null
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Apply Edited Wallpaper") }
                }
            }
        }
        return
    }

    val categories = listOf("All", "Built-in", "Gallery", "Nature", "Business", "Gradient", "AMOLED", "Animated")
    val filtered = wallpapers.filter { category == "All" || it.category.equals(category, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Background Studio") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                icon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
                text = { Text("Pick Photo") },
                modifier = Modifier.testTag("wallpaper_photo_picker_btn")
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ApexSurfaceCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SwitchRow("Random Wallpaper Rotation", randomRotation, onToggleRotation)
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(154.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { wp ->
                    val active = wp.id == activeWallpaperId
                    Surface(
                        onClick = { onSelectWallpaper(wp) },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) ApexColors.AnswerGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.height(210.dp)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            CallBackdropRenderer(
                                theme = CallThemeEntity(id = wp.id, name = wp.title, subtitle = ""),
                                wallpaperOverride = wp,
                                reducedMotion = true
                            )
                            Column(
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    StatusPillBadge(wp.category, Color.White)
                                    IconButton(onClick = { editing = wp }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Tune, contentDescription = "Edit wallpaper", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(wp.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestureCustomizationScreen(
    config: GestureConfigurationEntity,
    onBack: () -> Unit,
    onSaveConfig: (GestureConfigurationEntity) -> Unit
) {
    var draft by remember(config) { mutableStateOf(config) }
    var lastTestEvent by remember { mutableStateOf("Try dragging or tapping the live preview below!") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gesture Studio (8 Styles)") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    TextButton(onClick = { onSaveConfig(draft) }) { Text("Save") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            // Live Interactive Preview Box
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = ApexColors.BackgroundDark,
                    border = BorderStroke(1.dp, ApexColors.Primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StatusPillBadge("LIVE INTERACTIVE PREVIEW", ApexColors.AnswerGreen)
                        Spacer(Modifier.height(6.dp))
                        Text(lastTestEvent, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(10.dp))
                        // Keyed by style & test reset so users can test repeatedly
                        var attemptKey by remember { mutableIntStateOf(0) }
                        key(draft.style, attemptKey) {
                            IncomingCallGestureControl(
                                config = draft,
                                isCallRinging = true,
                                onAnswer = {
                                    lastTestEvent = "✓ ANSWER triggered (${GestureStyleType.fromKey(draft.style).displayName})"
                                    attemptKey++
                                },
                                onDecline = {
                                    lastTestEvent = "✕ DECLINE triggered (${GestureStyleType.fromKey(draft.style).displayName})"
                                    attemptKey++
                                }
                            )
                        }
                    }
                }
            }

            item {
                Text("Select Gesture Style", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GestureStyleType.entries.forEach { style ->
                        val selected = draft.style == style.key
                        ApexSurfaceCard(
                            onClick = { draft = draft.copy(style = style.key) },
                            accentGlow = if (selected) ApexColors.Primary else null
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(style.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                RadioButton(selected = selected, onClick = { draft = draft.copy(style = style.key) })
                            }
                        }
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Fine-Tune Sensitivity & Feel", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Activation Threshold: ${(draft.activationThreshold * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.activationThreshold, onValueChange = { draft = draft.copy(activationThreshold = it) }, valueRange = 0.45f..0.90f)

                    Text("Handle Size: ${draft.sliderSizeDp.toInt()}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.sliderSizeDp, onValueChange = { draft = draft.copy(sliderSizeDp = it) }, valueRange = 60f..86f)

                    Text("Animation Speed: ${"%.1f".format(draft.animationSpeed)}x", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.animationSpeed, onValueChange = { draft = draft.copy(animationSpeed = it) }, valueRange = 0.5f..1.5f)

                    Text("Haptic Intensity: ${(draft.hapticIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = draft.hapticIntensity, onValueChange = { draft = draft.copy(hapticIntensity = it) }, valueRange = 0f..1f)

                    SwitchRow("Invert Vertical Direction (Down to Answer)", draft.invertDirection) {
                        draft = draft.copy(invertDirection = it)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.answerHintText,
                        onValueChange = { draft = draft.copy(answerHintText = it) },
                        label = { Text("Answer Guidance Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.declineHintText,
                        onValueChange = { draft = draft.copy(declineHintText = it) },
                        label = { Text("Decline Guidance Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Button(
                    onClick = { onSaveConfig(draft) },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Apply Gesture Configuration") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactSpecificThemesScreen(
    contactThemes: List<ContactThemeEntity>,
    contacts: List<DeviceContact>,
    themes: List<CallThemeEntity>,
    onBack: () -> Unit,
    onAssignContactTheme: (DeviceContact, String) -> Unit,
    onRemoveContactTheme: (Long) -> Unit
) {
    var selectedContact by remember { mutableStateOf<DeviceContact?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contact-Specific Themes") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                    Text("Theme Resolution Priority", style = MaterialTheme.typography.titleSmall)
                    Text("1. Individual Contact  >  2. Contact Group  >  3. SIM Theme  >  4. Global Default", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item { Text("Assigned Contacts (${contactThemes.size})", style = MaterialTheme.typography.titleMedium) }
            items(contactThemes) { ct ->
                val themeName = themes.firstOrNull { it.id == ct.themeId }?.name ?: ct.themeId
                ApexSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ct.contactDisplayName.ifBlank { ct.normalizedNumber }, style = MaterialTheme.typography.titleSmall)
                            Text("Theme: $themeName", style = MaterialTheme.typography.bodySmall, color = ApexColors.Primary)
                        }
                        IconButton(onClick = { onRemoveContactTheme(ct.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove override")
                        }
                    }
                }
            }

            item { Text("Assign to Contact", style = MaterialTheme.typography.titleMedium) }
            items(contacts.take(30)) { c ->
                ApexSurfaceCard(onClick = { selectedContact = c }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ContactMonogramAvatar(name = c.displayName, sizeDp = 40)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(c.primaryNumber, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Pick Theme", style = MaterialTheme.typography.labelLarge, color = ApexColors.Primary)
                    }
                }
            }
        }
    }

    if (selectedContact != null) {
        val c = selectedContact!!
        AlertDialog(
            onDismissRequest = { selectedContact = null },
            title = { Text("Select Theme for ${c.displayName}") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(themes) { t ->
                        ListItem(
                            headlineContent = { Text(t.name) },
                            supportingContent = { Text(t.subtitle, maxLines = 1) },
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).let { m ->
                                m.padding(vertical = 2.dp)
                            },
                            trailingContent = {
                                TextButton(onClick = {
                                    onAssignContactTheme(c, t.id)
                                    selectedContact = null
                                }) { Text("Apply") }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedContact = null }) { Text("Close") } }
        )
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

package com.example

import android.Manifest
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.apexdialer.ApexApplication
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.datastore.LandingTab
import com.example.apexdialer.core.designsystem.ApexColors
import com.example.apexdialer.core.designsystem.ApexDialerTheme
import com.example.apexdialer.feature.callhistory.CallDetailsScreen
import com.example.apexdialer.feature.callhistory.CallHistoryScreen
import com.example.apexdialer.feature.contacts.*
import com.example.apexdialer.feature.dashboard.HomeDashboardScreen
import com.example.apexdialer.feature.dashboard.ProfessionalDialPadScreen
import com.example.apexdialer.feature.incall.CallActivity
import com.example.apexdialer.feature.incall.GestureStyleType
import com.example.apexdialer.feature.main.ApexMainViewModel
import com.example.apexdialer.feature.onboarding.OnboardingScreen
import com.example.apexdialer.feature.settings.*
import com.example.apexdialer.feature.simulator.InteractiveCallSimulatorScreen
import com.example.apexdialer.feature.smart.*
import com.example.apexdialer.feature.studios.*

private data class TopNavItem(val route: String, val label: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {

    private val viewModel: ApexMainViewModel by viewModels {
        val container = (application as ApexApplication).container
        ApexMainViewModel.Factory(container)
    }

    private var initialDialNumberState by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractDialNumber(intent)?.let { initialDialNumberState = it }

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            LaunchedEffect(prefs.screenshotProtection) {
                if (prefs.screenshotProtection) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            ApexDialerTheme(
                themeMode = prefs.appThemeMode,
                useDynamicColor = prefs.useDynamicColor,
                customAccentHex = prefs.customAccentHex,
                largeText = prefs.largeTextMode
            ) {
                ApexDialerRoot(
                    viewModel = viewModel,
                    initialDialNumber = initialDialNumberState,
                    onConsumeDialNumber = { initialDialNumberState = "" }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemData()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDialNumber(intent)?.let { initialDialNumberState = it }
    }

    private fun extractDialNumber(intent: Intent?): String? {
        if (intent == null) return null
        val data = intent.data
        if (data?.scheme == "tel") {
            return Uri.decode(data.schemeSpecificPart).orEmpty()
        }
        return null
    }
}

@Composable
private fun ApexDialerRoot(
    viewModel: ApexMainViewModel,
    initialDialNumber: String,
    onConsumeDialNumber: () -> Unit
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as ApexApplication).container }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val capabilityStatus by viewModel.capabilityStatus.collectAsStateWithLifecycle()
    val simAccounts by viewModel.simAccounts.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicates.collectAsStateWithLifecycle()
    val recentCalls by viewModel.recentCalls.collectAsStateWithLifecycle()
    val groupedCalls by viewModel.groupedCalls.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val analyticsDays by viewModel.analyticsDays.collectAsStateWithLifecycle()
    val liveCallState by viewModel.liveCallState.collectAsStateWithLifecycle()
    val themes by viewModel.themes.collectAsStateWithLifecycle()
    val wallpapers by viewModel.wallpapers.collectAsStateWithLifecycle()
    val gestureConfig by viewModel.gestureConfig.collectAsStateWithLifecycle()
    val quickResponses by viewModel.quickResponses.collectAsStateWithLifecycle()
    val simPreferences by viewModel.simPreferences.collectAsStateWithLifecycle()
    val ringtonePrefs by viewModel.ringtonePreferences.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val speedDials by viewModel.speedDials.collectAsStateWithLifecycle()
    val contactThemes by viewModel.contactThemes.collectAsStateWithLifecycle()
    val contactNotes by viewModel.contactNotes.collectAsStateWithLifecycle()
    val callNotes by viewModel.callNotes.collectAsStateWithLifecycle()
    val businessContacts by viewModel.businessContacts.collectAsStateWithLifecycle()
    val callOutcomes by viewModel.callOutcomes.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val blockedNumbers by viewModel.blockedNumbers.collectAsStateWithLifecycle()
    val spamRecords by viewModel.spamRecords.collectAsStateWithLifecycle()
    val callRules by viewModel.callRules.collectAsStateWithLifecycle()
    val ruleHistory by viewModel.ruleHistory.collectAsStateWithLifecycle()
    val backupHistory by viewModel.backupHistory.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val wallpaperBytes by viewModel.wallpaperBytes.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var pendingBackupPassword by remember { mutableStateOf("") }
    var isAppUnlocked by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refreshSystemData()
    }
    val permissionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshSystemData()
    }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshSystemData()
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportCallLogCsvToUri(context, uri)
    }
    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && pendingBackupPassword.length >= 6) {
            viewModel.exportEncryptedBackup(context, uri, pendingBackupPassword)
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && pendingBackupPassword.length >= 6) {
            viewModel.restoreEncryptedBackup(context, uri, pendingBackupPassword)
        }
    }
    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        if (uri != null) {
            val title = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "Custom Ringtone"
            viewModel.saveGlobalRingtone(title, uri.toString())
        }
    }

    val requestDefaultDialer: () -> Unit = {
        val intent = container.roleAndPermissionManager.createRequestDefaultDialerIntent()
        if (intent != null) roleLauncher.launch(intent) else viewModel.postStatus("Open Android Default Apps settings to pick Apex Dialer")
    }
    val requestCallScreening: () -> Unit = {
        val intent = container.roleAndPermissionManager.createRequestCallScreeningIntent()
        if (intent != null) roleLauncher.launch(intent) else viewModel.postStatus("Call Screening Role requires Android 10+")
    }
    val requestCorePermissions: () -> Unit = {
        permissionsLauncher.launch(container.roleAndPermissionManager.requiredRuntimePermissions())
    }
    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val openAppSettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        runCatching { context.startActivity(intent) }
    }
    val openFullScreenIntentSettings: () -> Unit = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null))
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    // Security safeguard: PIN lock NEVER blocks incoming/active calls or emergency calling
    if (prefs.appLockEnabled && hasPin && !isAppUnlocked && liveCallState.primaryCall == null) {
        PinLockOverlay(
            onVerifyPin = { viewModel.verifyPin(it) },
            onUnlocked = { isAppUnlocked = true },
            onOpenEmergencyDialer = {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:911"))
                runCatching { context.startActivity(intent) }
            }
        )
        return
    }

    // First-run onboarding wizard
    if (!prefs.onboardingCompleted && initialDialNumber.isBlank()) {
        OnboardingScreen(
            capabilityStatus = capabilityStatus,
            simAccounts = simAccounts,
            themes = themes.ifEmpty { ApexSeedData.builtInThemes },
            selectedSimMode = prefs.preferredSimMode,
            selectedGesture = GestureStyleType.fromKey(gestureConfig.style),
            selectedThemeId = prefs.globalThemeId,
            selectedAppThemeMode = prefs.appThemeMode,
            onRequestDefaultDialer = requestDefaultDialer,
            onRequestCorePermissions = requestCorePermissions,
            onRequestNotificationPermission = requestNotifPermission,
            onSelectSimMode = viewModel::setPreferredSimMode,
            onSelectGesture = { viewModel.saveGestureConfig(gestureConfig.copy(style = it.name)) },
            onSelectCallTheme = viewModel::applyGlobalTheme,
            onSelectAppThemeMode = viewModel::setThemeMode,
            onFinish = { viewModel.setOnboardingCompleted() }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner!!)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(initialDialNumber) {
        if (initialDialNumber.isNotBlank()) {
            navController.navigate("keypad") { launchSingleTop = true }
        }
    }

    val topDestinations = listOf(
        TopNavItem("home", "Home", Icons.Rounded.Home),
        TopNavItem("recents", "Recents", Icons.Rounded.History),
        TopNavItem("keypad", "Keypad", Icons.Rounded.Dialpad),
        TopNavItem("contacts", "Contacts", Icons.Rounded.Contacts),
        TopNavItem("favorites", "Favorites", Icons.Rounded.Star),
        TopNavItem("settings", "Settings", Icons.Rounded.Settings)
    )
    val isTopLevel = topDestinations.any { it.route == currentRoute }

    val startDestination = remember(prefs.defaultLandingTab, initialDialNumber) {
        if (initialDialNumber.isNotBlank()) "keypad"
        else when (prefs.defaultLandingTab) {
            LandingTab.HOME -> "home"
            LandingTab.RECENTS -> "recents"
            LandingTab.KEYPAD -> "keypad"
            LandingTab.CONTACTS -> "contacts"
            LandingTab.FAVORITES -> "favorites"
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar {
                        topDestinations.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isTopLevel && useNavRail) {
                    NavigationRail {
                        topDestinations.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Active live Telecom call return banner
                    val liveCall = liveCallState.primaryCall
                    if (liveCall != null) {
                        Surface(
                            color = ApexColors.AnswerGreen,
                            shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    context.startActivity(Intent(context, CallActivity::class.java))
                                }
                                .testTag("return_to_call_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, tint = Color.White)
                                    Text("Return to call • ${liveCall.displayName}", color = Color.White, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(liveCall.state.name, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable("home") {
                            HomeDashboardScreen(
                                prefs = prefs,
                                capabilityStatus = capabilityStatus,
                                simAccounts = simAccounts,
                                favorites = favorites,
                                contacts = contacts,
                                recentCalls = recentCalls,
                                pendingRemindersCount = reminders.count { !it.isCompleted },
                                onSearchQuery = {},
                                onPlaceCall = viewModel::placeCall,
                                onRequestDefaultDialer = requestDefaultDialer,
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }

                        composable("recents") {
                            CallHistoryScreen(
                                groupedLogs = groupedCalls,
                                hasCallLogPermission = capabilityStatus.hasReadCallLog,
                                businessContacts = businessContacts,
                                onRequestPermission = requestCorePermissions,
                                onCallBack = viewModel::placeCall,
                                onOpenDetails = { num -> navController.navigate("call_details/${Uri.encode(num)}") },
                                onSendSms = { viewModel.openSms(it) },
                                onOpenWhatsApp = viewModel::openWhatsApp,
                                onBlockNumber = { num, reason -> viewModel.addBlock(num, "EXACT", reason, "REJECT", null) },
                                onDeleteEntry = viewModel::deleteCallEntry,
                                onClearAll = viewModel::clearCallHistory,
                                onExportCsv = { csvExportLauncher.launch("apex_call_history.csv") },
                                onScheduleReminder = { num, name, mins -> viewModel.createReminder(name, num, "Follow-up call", mins) },
                                onAddNote = viewModel::addCallNote
                            )
                        }

                        composable("keypad") {
                            ProfessionalDialPadScreen(
                                initialNumber = initialDialNumber,
                                prefs = prefs,
                                simAccounts = simAccounts,
                                contacts = contacts,
                                recentCalls = recentCalls,
                                speedDials = speedDials,
                                onPlaceCall = { num, sim ->
                                    onConsumeDialNumber()
                                    viewModel.placeCall(num, sim)
                                },
                                onChangeStyle = viewModel::setDialPadStyle,
                                onAddToContacts = { num -> navController.navigate("add_contact?number=${Uri.encode(num)}") }
                            )
                        }

                        composable("contacts") {
                            ContactsListScreen(
                                contacts = contacts,
                                groups = groups,
                                duplicatesCount = duplicates.size,
                                hasContactsPermission = capabilityStatus.hasReadContacts,
                                onRequestPermission = requestCorePermissions,
                                onOpenContact = { id -> navController.navigate("contact_details/$id") },
                                onAddContact = { navController.navigate("add_contact") },
                                onOpenDuplicates = { navController.navigate("duplicate_contacts") },
                                onOpenGroups = { navController.navigate("contact_groups") },
                                onCall = { viewModel.placeCall(it) }
                            )
                        }

                        composable("favorites") {
                            FavoritesAndSpeedDialScreen(
                                favorites = favorites,
                                speedDials = speedDials,
                                contacts = contacts,
                                onCall = viewModel::placeCall,
                                onSms = { viewModel.openSms(it) },
                                onWhatsApp = viewModel::openWhatsApp,
                                onRemoveFavorite = viewModel::removeFavorite,
                                onAssignSpeedDial = viewModel::assignSpeedDial,
                                onClearSpeedDial = viewModel::clearSpeedDial,
                                onAddFavorite = viewModel::toggleFavorite
                            )
                        }

                        composable("speed_dial") {
                            FavoritesAndSpeedDialScreen(
                                favorites = favorites,
                                speedDials = speedDials,
                                contacts = contacts,
                                onCall = viewModel::placeCall,
                                onSms = { viewModel.openSms(it) },
                                onWhatsApp = viewModel::openWhatsApp,
                                onRemoveFavorite = viewModel::removeFavorite,
                                onAssignSpeedDial = viewModel::assignSpeedDial,
                                onClearSpeedDial = viewModel::clearSpeedDial,
                                onAddFavorite = viewModel::toggleFavorite
                            )
                        }

                        composable("settings") {
                            SettingsHubScreen(
                                capabilityStatus = capabilityStatus,
                                onNavigate = { navController.navigate(it) }
                            )
                        }

                        composable(
                            route = "call_details/{number}",
                            arguments = listOf(navArgument("number") { type = NavType.StringType })
                        ) { entry ->
                            val norm = Uri.decode(entry.arguments?.getString("number").orEmpty())
                            CallDetailsScreen(
                                normalizedNumber = norm,
                                entries = recentCalls.filter { it.normalizedNumber == norm },
                                notes = callNotes.filter { it.normalizedNumber == norm },
                                decryptNote = viewModel::decryptCallNote,
                                onBack = { navController.popBackStack() },
                                onCall = { viewModel.placeCall(it) },
                                onSendSms = { viewModel.openSms(it) },
                                onBlock = { num, reason -> viewModel.addBlock(num, "EXACT", reason, "REJECT", null) },
                                onAddNote = viewModel::addCallNote,
                                onAddReminder = { num, name, mins -> viewModel.createReminder(name, num, "Callback reminder", mins) }
                            )
                        }

                        composable(
                            route = "contact_details/{id}",
                            arguments = listOf(navArgument("id") { type = NavType.LongType })
                        ) { entry ->
                            val id = entry.arguments?.getLong("id") ?: -1L
                            val contact = contacts.firstOrNull { it.id == id }
                            val isFav = contact != null && favorites.any { it.normalizedNumber == contact.normalizedPrimaryNumber }
                            val notes = contact?.let { c -> contactNotes.filter { it.normalizedNumber == c.normalizedPrimaryNumber } }.orEmpty()
                            ContactDetailScreen(
                                contact = contact,
                                isFavorite = isFav,
                                notes = notes,
                                decryptNote = viewModel::decryptContactNote,
                                vCardText = contact?.let(viewModel::buildVCard).orEmpty(),
                                onBack = { navController.popBackStack() },
                                onCall = { viewModel.placeCall(it) },
                                onSms = { viewModel.openSms(it) },
                                onWhatsApp = viewModel::openWhatsApp,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onMarkBusiness = viewModel::markContactAsBusiness,
                                onAssignTheme = { navController.navigate("contact_themes") },
                                onSaveNote = viewModel::saveContactNote,
                                onDeleteContact = { cid -> viewModel.deleteContact(cid) { navController.popBackStack() } }
                            )
                        }

                        composable(
                            route = "add_contact?number={number}",
                            arguments = listOf(navArgument("number") { type = NavType.StringType; defaultValue = "" })
                        ) { entry ->
                            val prefilled = Uri.decode(entry.arguments?.getString("number").orEmpty())
                            AddContactScreen(
                                prefilledNumber = prefilled,
                                onBack = { navController.popBackStack() },
                                onSave = { name, phone, email, company, title ->
                                    viewModel.createContact(name, phone, email, company, title) { navController.popBackStack() }
                                }
                            )
                        }

                        composable("duplicate_contacts") {
                            DuplicateContactsScreen(
                                clusters = duplicates,
                                onBack = { navController.popBackStack() },
                                onOpenContact = { id -> navController.navigate("contact_details/$id") }
                            )
                        }

                        composable("contact_groups") {
                            ContactGroupsScreen(
                                groups = groups,
                                themes = themes.ifEmpty { ApexSeedData.builtInThemes },
                                onBack = { navController.popBackStack() },
                                onAddGroup = viewModel::addGroup,
                                onAssignGroupTheme = viewModel::assignGroupTheme
                            )
                        }

                        composable("simulator") {
                            InteractiveCallSimulatorScreen(
                                themes = themes.ifEmpty { ApexSeedData.builtInThemes },
                                wallpapers = wallpapers,
                                gestureConfig = gestureConfig,
                                quickResponses = quickResponses,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("theme_gallery") {
                            CallThemeGalleryScreen(
                                themes = themes.ifEmpty { ApexSeedData.builtInThemes },
                                activeGlobalThemeId = prefs.globalThemeId,
                                onBack = { navController.popBackStack() },
                                onApplyGlobal = viewModel::applyGlobalTheme,
                                onEditTheme = { tid -> navController.navigate("theme_designer/$tid") },
                                onDuplicateTheme = viewModel::duplicateTheme,
                                onDeleteCustomTheme = viewModel::deleteCustomTheme,
                                onOpenSimulator = { navController.navigate("simulator") }
                            )
                        }

                        composable(
                            route = "theme_designer/{themeId}",
                            arguments = listOf(navArgument("themeId") { type = NavType.StringType })
                        ) { entry ->
                            val tid = entry.arguments?.getString("themeId").orEmpty()
                            val base = themes.firstOrNull { it.id == tid } ?: ApexSeedData.builtInThemes.first()
                            CallThemeDesignerScreen(
                                baseTheme = base,
                                onBack = { navController.popBackStack() },
                                onSaveTheme = { updated, applyNow ->
                                    viewModel.saveTheme(updated, applyNow)
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable("wallpaper_studio") {
                            WallpaperStudioScreen(
                                wallpapers = wallpapers,
                                activeWallpaperId = prefs.activeWallpaperId,
                                randomRotation = prefs.randomWallpaperRotation,
                                onBack = { navController.popBackStack() },
                                onToggleRotation = viewModel::setRandomWallpaperRotation,
                                onSelectWallpaper = viewModel::selectWallpaper,
                                onSaveEditedWallpaper = viewModel::saveWallpaperAsset,
                                onImportPhotoUri = viewModel::importWallpaperFromPhotoPicker
                            )
                        }

                        composable("gesture_studio") {
                            GestureCustomizationScreen(
                                config = gestureConfig,
                                onBack = { navController.popBackStack() },
                                onSaveConfig = {
                                    viewModel.saveGestureConfig(it)
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable("contact_themes") {
                            ContactSpecificThemesScreen(
                                contactThemes = contactThemes,
                                contacts = contacts,
                                themes = themes.ifEmpty { ApexSeedData.builtInThemes },
                                onBack = { navController.popBackStack() },
                                onAssignContactTheme = viewModel::assignContactTheme,
                                onRemoveContactTheme = viewModel::removeContactTheme
                            )
                        }

                        composable("business_dashboard") {
                            BusinessDashboardScreen(
                                businessContacts = businessContacts,
                                outcomes = callOutcomes,
                                pendingReminders = reminders.filter { !it.isCompleted },
                                onBack = { navController.popBackStack() },
                                onCall = { viewModel.placeCall(it) },
                                onAddBusinessContact = viewModel::addBusinessContact,
                                onLogOutcome = viewModel::logCallOutcome,
                                onDeleteBusinessContact = viewModel::deleteBusinessContact
                            )
                        }

                        composable("reminders") {
                            CallbackRemindersScreen(
                                reminders = reminders,
                                onBack = { navController.popBackStack() },
                                onCall = { viewModel.placeCall(it) },
                                onCreateReminder = viewModel::createReminder,
                                onToggleCompleted = viewModel::toggleReminderCompleted,
                                onDeleteReminder = viewModel::deleteReminder
                            )
                        }

                        composable("analytics") {
                            CallAnalyticsDashboardScreen(
                                analytics = analytics,
                                daysWindow = analyticsDays,
                                pendingRemindersCount = reminders.count { !it.isCompleted },
                                onChangeDaysWindow = viewModel::setAnalyticsDays,
                                onExportCsv = { csvExportLauncher.launch("apex_analytics_calls.csv") },
                                onRequestPermission = requestCorePermissions,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("blocking") {
                            BlockingAndSpamScreen(
                                prefs = prefs,
                                isScreeningRoleHeld = capabilityStatus.isCallScreeningApp,
                                blockedNumbers = blockedNumbers,
                                spamRecords = spamRecords,
                                onBack = { navController.popBackStack() },
                                onRequestScreeningRole = requestCallScreening,
                                onToggleBlockUnknown = viewModel::setBlockUnknown,
                                onToggleBlockPrivate = viewModel::setBlockPrivate,
                                onToggleBlockInternational = viewModel::setBlockInternational,
                                onAddBlock = viewModel::addBlock,
                                onRemoveBlock = viewModel::removeBlock,
                                onRemoveSpam = viewModel::removeSpam
                            )
                        }

                        composable("smart_rules") {
                            SmartCallRulesScreen(
                                rules = callRules,
                                history = ruleHistory,
                                onBack = { navController.popBackStack() },
                                onToggleRule = viewModel::toggleRule,
                                onAddRule = viewModel::addRule,
                                onDeleteRule = viewModel::deleteRule
                            )
                        }

                        composable("permissions_dashboard") {
                            PermissionsAndDefaultDialerScreen(
                                capabilityStatus = capabilityStatus,
                                onBack = { navController.popBackStack() },
                                onRequestDefaultDialer = requestDefaultDialer,
                                onRequestCallScreening = requestCallScreening,
                                onRequestPermissions = requestCorePermissions,
                                onOpenFullScreenIntentSettings = openFullScreenIntentSettings,
                                onOpenAppSettings = openAppSettings
                            )
                        }

                        composable("sim_management") {
                            SimManagementScreen(
                                simAccounts = simAccounts,
                                simPreferences = simPreferences,
                                themes = themes.ifEmpty { ApexSeedData.builtInThemes },
                                preferredSimMode = prefs.preferredSimMode,
                                onBack = { navController.popBackStack() },
                                onChangePreferredMode = viewModel::setPreferredSimMode,
                                onSaveSimPreference = viewModel::saveSimPreference
                            )
                        }

                        composable("general_settings") {
                            GeneralSettingsScreen(
                                prefs = prefs,
                                onBack = { navController.popBackStack() },
                                onThemeMode = viewModel::setThemeMode,
                                onDynamicColor = viewModel::setDynamicColor,
                                onAccentHex = viewModel::setAccentHex,
                                onLandingTab = viewModel::setLandingTab,
                                onDialPadStyle = viewModel::setDialPadStyle,
                                onKeypadSounds = viewModel::setKeypadSounds,
                                onHaptics = viewModel::setHaptics,
                                onPostCallSummary = viewModel::setPostCallSummary,
                                onCompactLayout = viewModel::setCompactLayout,
                                onLargeText = viewModel::setLargeText,
                                onReducedMotion = viewModel::setReducedMotion,
                                onOneHanded = viewModel::setOneHanded,
                                onVoicemailNumber = viewModel::setVoicemailNumber
                            )
                        }

                        composable("security_settings") {
                            SecuritySettingsScreen(
                                prefs = prefs,
                                hasPin = hasPin,
                                onBack = { navController.popBackStack() },
                                onSetPin = viewModel::setPin,
                                onClearPin = viewModel::clearPin,
                                onToggleAppLock = viewModel::setAppLock,
                                onToggleHideNotesLockScreen = viewModel::setHideNotesLockScreen,
                                onToggleScreenshotProtection = viewModel::setScreenshotProtection
                            )
                        }

                        composable("backup_restore") {
                            BackupAndRestoreScreen(
                                history = backupHistory,
                                statusMessage = statusBanner,
                                onBack = { navController.popBackStack() },
                                onExportEncrypted = { pass ->
                                    pendingBackupPassword = pass
                                    backupExportLauncher.launch("apex_dialer_backup.apexbak")
                                },
                                onImportEncrypted = { pass ->
                                    pendingBackupPassword = pass
                                    backupImportLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        }

                        listOf(
                            "ringtones" to "ringtones",
                            "notification_settings" to "notifications",
                            "quick_responses" to "quick_responses",
                            "storage_management" to "storage",
                            "diagnostics" to "diagnostics",
                            "about" to "about"
                        ).forEach { (route, mode) ->
                            composable(route) {
                                SystemToolScreen(
                                    mode = mode,
                                    prefs = prefs,
                                    capabilityStatus = capabilityStatus,
                                    liveCallState = liveCallState,
                                    simCount = simAccounts.size,
                                    ringtonePrefs = ringtonePrefs,
                                    quickResponses = quickResponses,
                                    diagnosticLogs = diagnosticLogs,
                                    wallpaperStorageBytes = wallpaperBytes,
                                    onBack = { navController.popBackStack() },
                                    onPickRingtone = {
                                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Apex Dialer Ringtone")
                                        }
                                        ringtoneLauncher.launch(intent)
                                    },
                                    onSaveVibrationPattern = viewModel::saveGlobalVibration,
                                    onToggleMissedNotifs = viewModel::setMissedNotifs,
                                    onToggleBlockedNotifs = viewModel::setBlockedNotifs,
                                    onToggleRedactNotifs = viewModel::setRedactNotifs,
                                    onAddQuickResponse = viewModel::addQuickResponse,
                                    onDeleteQuickResponse = viewModel::deleteQuickResponse,
                                    onClearCustomWallpapers = viewModel::clearImportedWallpapers,
                                    onClearDiagnosticLogs = viewModel::clearDiagnosticLogs,
                                    onOpenSimulator = { navController.navigate("simulator") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.apexdialer.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.apexdialer.core.database.entities.CallThemeEntity
import com.example.apexdialer.core.datastore.AppThemeMode
import com.example.apexdialer.core.designsystem.ApexColors
import com.example.apexdialer.core.designsystem.ApexSurfaceCard
import com.example.apexdialer.core.designsystem.StatusPillBadge
import com.example.apexdialer.core.permissions.CapabilityStatus
import com.example.apexdialer.core.telecom.SimAccountInfo
import com.example.apexdialer.feature.incall.GestureStyleType

@Composable
fun OnboardingScreen(
    capabilityStatus: CapabilityStatus,
    simAccounts: List<SimAccountInfo>,
    themes: List<CallThemeEntity>,
    selectedSimMode: String,
    selectedGesture: GestureStyleType,
    selectedThemeId: String,
    selectedAppThemeMode: AppThemeMode,
    onRequestDefaultDialer: () -> Unit,
    onRequestCorePermissions: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSelectSimMode: (String) -> Unit,
    onSelectGesture: (GestureStyleType) -> Unit,
    onSelectCallTheme: (String) -> Unit,
    onSelectAppThemeMode: (AppThemeMode) -> Unit,
    onFinish: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 10

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ApexColors.BackgroundDark, Color(0xFF0F172A), Color(0xFF060B17))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: progress & skip optional
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPillBadge(text = "Step ${step + 1} of $totalSteps", color = ApexColors.Primary)
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("onboarding_skip_btn")
                ) {
                    Text("Skip Setup", color = ApexColors.TextSecondaryDark)
                }
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (step + 1f) / totalSteps },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = ApexColors.Primary,
                trackColor = ApexColors.ElevatedDark
            )

            Spacer(Modifier.height(22.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (currentStep) {
                        0 -> OnboardingHeroStep(
                            title = "Welcome to Apex Dialer",
                            body = "A native, offline-first Android phone replacement powered by the official Android Telecom Framework—built for speed, privacy, and total visual personalization.",
                            badge = "ZERO ADS • 100% OFFLINE"
                        )
                        1 -> OnboardingFeatureStep(
                            icon = Icons.Rounded.Shield,
                            accent = ApexColors.AnswerGreen,
                            title = "Smart Call Management",
                            body = "Manage real cellular calls, dual SIM accounts, local CallScreeningService protection, smart automation rules, business outcomes, and callback reminders."
                        )
                        2 -> OnboardingFeatureStep(
                            icon = Icons.Rounded.Wallpaper,
                            accent = ApexColors.Secondary,
                            title = "Customizable Full-Screen Call UI",
                            body = "Choose from 15 built-in themes, full-screen caller photos, 8 gesture styles including vertical swipe-up to answer, and contact-specific themes."
                        )
                        3 -> {
                            OnboardingActionStep(
                                icon = Icons.Rounded.PhoneAndroid,
                                accent = ApexColors.Primary,
                                title = "Set as Default Phone App",
                                body = "Android requires the Default Dialer role (ROLE_DIALER) so Apex Dialer can display custom incoming/outgoing call screens and control active calls.",
                                statusLabel = if (capabilityStatus.isDefaultDialer) "Active Default Dialer" else "Not Yet Set",
                                isGranted = capabilityStatus.isDefaultDialer,
                                actionLabel = if (capabilityStatus.isDefaultDialer) "Default Dialer Ready" else "Grant Default Phone Role",
                                onAction = onRequestDefaultDialer
                            )
                        }
                        4 -> {
                            val granted = capabilityStatus.hasReadContacts && capabilityStatus.hasReadCallLog && capabilityStatus.hasCallPhone
                            OnboardingActionStep(
                                icon = Icons.Rounded.Contacts,
                                accent = ApexColors.CyanAccent,
                                title = "Contacts, Phone & Call History",
                                body = "Used strictly on-device for caller ID, T9 search, call history sync, and local analytics. Your contacts are never uploaded.",
                                statusLabel = if (granted) "Core Permissions Granted" else "Permissions Needed",
                                isGranted = granted,
                                actionLabel = if (granted) "Permissions Granted" else "Grant Core Permissions",
                                onAction = onRequestCorePermissions
                            )
                        }
                        5 -> {
                            OnboardingActionStep(
                                icon = Icons.Rounded.NotificationsActive,
                                accent = ApexColors.WarningAmber,
                                title = "Call & Reminder Notifications",
                                body = "Required on Android 13+ for incoming CallStyle alerts, ongoing call duration controls, missed call badges, and callback reminders.",
                                statusLabel = if (capabilityStatus.hasNotifications) "Notifications Enabled" else "Permission Recommended",
                                isGranted = capabilityStatus.hasNotifications,
                                actionLabel = if (capabilityStatus.hasNotifications) "Notifications Ready" else "Enable Notifications",
                                onAction = onRequestNotificationPermission
                            )
                        }
                        6 -> {
                            Text("Configure Preferred SIM", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Choose how outgoing calls route on dual-SIM devices.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApexColors.TextSecondaryDark,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            val options = buildList {
                                add("ASK" to "Always Ask Before Calling")
                                simAccounts.forEachIndexed { idx, sim ->
                                    add("SIM_${idx + 1}" to "${sim.label} (Slot ${idx + 1})")
                                }
                                if (simAccounts.size < 2) add("SIM_2" to "SIM 2 (When Present)")
                            }
                            options.forEach { (key, label) ->
                                ApexSurfaceCard(
                                    onClick = { onSelectSimMode(key) },
                                    accentGlow = if (selectedSimMode == key) ApexColors.Primary else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.SimCard, contentDescription = null, tint = ApexColors.Primary)
                                        Spacer(Modifier.width(12.dp))
                                        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        RadioButton(selected = selectedSimMode == key, onClick = { onSelectSimMode(key) })
                                    }
                                }
                            }
                        }
                        7 -> {
                            Text("Incoming Call Gesture Style", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Swipe up to answer is default, or pick any of 8 styles.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApexColors.TextSecondaryDark,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GestureStyleType.entries.take(5).forEach { style ->
                                    ApexSurfaceCard(
                                        onClick = { onSelectGesture(style) },
                                        accentGlow = if (selectedGesture == style) ApexColors.AnswerGreen else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(style.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = ApexColors.TextSecondaryDark)
                                            }
                                            RadioButton(selected = selectedGesture == style, onClick = { onSelectGesture(style) })
                                        }
                                    }
                                }
                            }
                        }
                        8 -> {
                            Text("Select Default Call Background", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "You can customize per contact, group, or SIM anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApexColors.TextSecondaryDark
                            )
                            Spacer(Modifier.height(16.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(themes.take(8)) { theme ->
                                    ApexSurfaceCard(
                                        onClick = { onSelectCallTheme(theme.id) },
                                        accentGlow = if (selectedThemeId == theme.id) ApexColors.Primary else null,
                                        modifier = Modifier.width(160.dp)
                                    ) {
                                        Text(theme.name, style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            theme.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ApexColors.TextSecondaryDark,
                                            maxLines = 2
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        if (selectedThemeId == theme.id) {
                                            StatusPillBadge("Selected", ApexColors.AnswerGreen)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text("Choose Application Theme", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "All modes respect edge-to-edge display cutouts and contrast.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ApexColors.TextSecondaryDark,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            AppThemeMode.entries.forEach { mode ->
                                ApexSurfaceCard(
                                    onClick = { onSelectAppThemeMode(mode) },
                                    accentGlow = if (selectedAppThemeMode == mode) ApexColors.Primary else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = when (mode) {
                                                AppThemeMode.DARK -> "Midnight Dark (Signature)"
                                                AppThemeMode.AMOLED -> "Pure AMOLED Black"
                                                AppThemeMode.LIGHT -> "Crisp Daylight"
                                                AppThemeMode.SYSTEM -> "Follow System Theme"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        RadioButton(selected = selectedAppThemeMode == mode, onClick = { onSelectAppThemeMode(mode) })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step < totalSteps - 1) step++ else onFinish()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(if (step > 0) 2f else 1f)
                        .height(54.dp)
                        .testTag("onboarding_next_btn")
                ) {
                    Text(if (step < totalSteps - 1) "Continue" else "Launch Apex Dialer")
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeroStep(title: String, body: String, badge: String) {
    Image(
        painter = painterResource(R.drawable.img_apex_icon_fg_1796680387607),
        contentDescription = "Apex Dialer Emblem",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(128.dp)
            .clip(RoundedCornerShape(32.dp))
    )
    Spacer(Modifier.height(22.dp))
    StatusPillBadge(text = badge, color = ApexColors.AnswerGreen)
    Spacer(Modifier.height(14.dp))
    Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = ApexColors.TextSecondaryDark, textAlign = TextAlign.Center)
}

@Composable
private fun OnboardingFeatureStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.18f),
        modifier = Modifier.size(92.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
        }
    }
    Spacer(Modifier.height(22.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = ApexColors.TextSecondaryDark, textAlign = TextAlign.Center)
}

@Composable
private fun OnboardingActionStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String,
    statusLabel: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    OnboardingFeatureStep(icon, accent, title, body)
    Spacer(Modifier.height(16.dp))
    StatusPillBadge(text = statusLabel, color = if (isGranted) ApexColors.AnswerGreen else ApexColors.WarningAmber)
    Spacer(Modifier.height(18.dp))
    FilledTonalButton(
        onClick = onAction,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(actionLabel, fontWeight = FontWeight.SemiBold)
    }
}

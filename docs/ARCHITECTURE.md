# Apex Dialer – System Architecture & Design Specifications

## 1. Complete System Architecture

```text
+---------------------------------------------------------------------------------+
|                         Presentation Layer (Jetpack Compose)                    |
|  MainActivity (Navigation Compose)    |   CallActivity (showWhenLocked/Edge2Edge)|
|  Dashboard | Dialpad | Recents |      |   IncomingCall | OutgoingCall | Ongoing  |
|  Contacts  | Favorites | Business |   |   CallWaiting | Conference | DTMF       |
|  Analytics | Rules | Blocking |       |   GestureEngine (8 Styles + Animatable) |
|  ThemeStudio | WallpaperStudio | Sim  |   Interactive Call Simulator (Isolated) |
+-------------------+-----------------------------------+-------------------------+
                    | StateFlow / UiEvents              | CallUiState / Actions
                    v                                   v
+---------------------------------------------------------------------------------+
|                        Domain & Coordination Layer                              |
|  CallStateManager | CallActionHandler | CallAudioController | CallThemeResolver |
|  IncomingCallCoordinator | SmartRuleEvaluator | CallerIdResolver | T9Matcher    |
+-------------------+-----------------------------------+-------------------------+
                    |                                   |
        +-----------+-----------+           +-----------+-----------+
        v                       v           v                       v
+-----------------+   +-------------------+ +-------------------+ +---------------+
| Telecom Layer   |   | System Providers  | | Local Persistence | | Security/Util |
| ApexInCallSvc   |   | ContactsContract  | | Room (31 tables)  | | KeystoreCrypto|
| ApexScreeningSvc|   | CallLog.Calls     | | DataStore Prefs   | | BackupEngine  |
| TelecomManager  |   | PhoneAccountRepo  | | Internal Media    | | Diagnostics   |
| CallStyle Notif |   | RoleManager       | | AlarmManager Rem  | | BiometricLock |
+-----------------+   +-------------------+ +-------------------+ +---------------+
```

## 2. Package / Module Dependency Diagram

```text
app (MainActivity, ApexApplication, ApexContainer, Navigation)
 ├── feature/* (onboarding, dashboard, dialpad, incall, callhistory, contacts,
 │              favorites, blocking, rules, business, analytics, themes,
 │              wallpaperstudio, gesturestudio, simulator, settings)
 ├── services/* (incall/ApexInCallService, screening/ApexCallScreeningService,
 │               reminders/CallbackReminderReceiver)
 └── core/*
      ├── designsystem (Theme, Typography, Color, Shapes, Motion)
      ├── telecom (CallStateManager, CallActionHandler, CallAudioController,
      │            TelecomRepository, PhoneAccountRepository, CallThemeResolver)
      ├── database (ApexDatabase, 31 Room Entities, DAOs)
      ├── datastore (AppPreferencesRepository)
      ├── security (KeystoreCryptoManager, EncryptedBackupManager, PinLockManager)
      ├── permissions (RoleAndPermissionManager)
      ├── notifications (CallNotificationManager, CallActionReceiver)
      ├── contacts (ContactRepository, T9SearchEngine)
      ├── calllog (CallHistoryRepository)
      ├── media (WallpaperStorageManager)
      └── common (PhoneNumberUtils, DateTimeUtils, DiagnosticsLogger)
```

## 3. Android Telecom Lifecycle Diagram

```text
[Cellular Network / TelecomManager]
        |
        | onBind()
        v
[ApexInCallService] ──> attaches CallAudioController & CallStateManager
        |
        | onCallAdded(call)
        v
   Register Call.Callback ──> Map Call.state to ApexCallState
        |
        +──> STATE_RINGING ──> IncomingCallCoordinator
        |         ├── Resolve Contact + Local Caller ID + Theme Priority
        |         ├── Post High-Priority CallStyle Notification (with FullScreenIntent)
        |         └── Launch CallActivity (showWhenLocked + turnScreenOn)
        |
        +──> STATE_DIALING / STATE_CONNECTING ──> Launch CallActivity (Outgoing UI)
        |
        +──> STATE_ACTIVE / STATE_HOLDING ──> Update Ongoing Notification & Active UI
        |
        +──> STATE_DISCONNECTED ──> Unregister Call.Callback
                  ├── Trigger Post-Call Summary Prompt (when configured)
                  ├── Cancel Call Notification
                  └── When calls.isEmpty() -> Close CallActivity
```

## 4. Incoming Call Handling Sequence

```text
1. Carrier delivers call -> Android Telecom Framework invokes ApexCallScreeningService.onScreenCall().
2. ApexCallScreeningService checks local emergency safeguard, whitelist, blocklist, prefix rules,
   and Smart Call Rules within <200ms (strictly inside Android's 5-second limit).
3. If allowed -> Android Telecom invokes ApexInCallService.onCallAdded(call).
4. CallStateManager immediately publishes CallSession(state = RINGING) with immediate default theme
   so answer/decline controls render with zero blocking delay.
5. IncomingCallCoordinator asynchronously enriches contact details, category, private notes
   (hidden on lock screen), and resolves theme (Contact > Group > SIM > Global).
6. CallNotificationManager posts NotificationCompat.CallStyle.forIncomingCall() with FullScreenIntent
   and Answer/Decline PendingIntents.
7. User interacts with Gesture Engine -> validates call.state == RINGING -> invokes one-time
   call.answer(VideoProfile.STATE_AUDIO_ONLY) or call.reject(false, null).
```

## 5. Vertical Drag Gesture State Machine

```text
           [IDLE (offsetY = 0)]
                 |
      onDragStart (touch down inside handle)
                 v
           [DRAGGING]
            /    |    \
   offsetY < 0   |   offsetY > 0
  (toward top)   |  (toward bottom)
        v        |        v
 [ANSWER_ZONE]   |  [DECLINE_ZONE]
  progress 0..1  |   progress 0..1
  (haptic tick   |   (haptic tick
   at threshold) |    at threshold)
        \        |        /
         onDragEnd / Cancel
                 |
   +-------------+-------------+
   |                           |
progress >= threshold     progress < threshold
OR velocity >= minVel     OR call state != RINGING
   |                           |
   v                           v
[COMMITTED (one-shot)]    [CANCELLED]
execute answer/decline    spring animate back to 0
lock further triggers     return to [IDLE]
```

## 6. Call Screen Navigation Map

- **Main App (`MainActivity`)**:
  - `splash` -> `onboarding` (first launch) or configured `defaultLanding` (`home`, `recents`, `keypad`, `contacts`, `favorites`, `settings`)
  - Bottom Navigation Tabs: `home` / `recents` / `keypad` / `contacts` / `favorites` / `settings` (5-slot configurable bar)
  - Detail & Studio Sub-routes:
    - `call_details/{number}`, `contact_details/{contactId}`, `contact_editor?contactId={id}`, `contact_groups`, `duplicate_contacts`, `speed_dial`
    - `business_dashboard`, `call_notes/{number}`, `reminders`, `analytics`
    - `blocking`, `spam_management`, `smart_rules`
    - `theme_gallery`, `theme_designer?themeId={id}`, `contact_themes`, `wallpaper_studio`, `wallpaper_editor/{wallpaperId}`, `gesture_studio`, `simulator`
    - `sim_management`, `ringtones`, `notification_settings`, `security_settings`, `backup_restore`, `storage_management`, `diagnostics`, `permissions_dashboard`, `default_dialer_setup`, `quick_responses`, `general_settings`, `about`
- **Dedicated Call Task (`CallActivity`)**:
  - Dynamically renders `IncomingCallScreen`, `OutgoingCallScreen`, `OngoingCallScreen` (with DTMF Sheet, Audio Route Sheet, Call Waiting Strip, Conference Manager), or `PostCallSummaryScreen`.

## 7. Development Roadmap & Acceptance Criteria

- **Phase 1 (Foundation)**: Clean packages, M3 design system, 31-entity Room DB, DataStore, Navigation, RoleManager, Permissions, Telecom services. *Criteria*: App builds cleanly, requests `ROLE_DIALER`, initializes DB without main-thread queries.
- **Phase 2 (Core Calling)**: Dial pad, `TelecomManager.placeCall`, `ApexInCallService`, audio routing (`CallEndpoint` / `CallAudioState`), hold/swap/merge/DTMF, dual SIM. *Criteria*: All call actions gated by live Telecom capabilities.
- **Phase 3 (Premium Call UI)**: Vertical drag gesture state machine, 8 gesture styles, 15 built-in themes, Theme Designer, Wallpaper Studio, Contact-Specific Theme priority, Interactive Simulator. *Criteria*: Zero-latency render, spring reset on cancel, one-shot execution, simulator clearly badged.
- **Phase 4 (Contacts & History)**: `ContactsContract` & `CallLog.Calls` repos, T9 search, favorites, speed dial 2–9, grouped recents, notes & quick responses. *Criteria*: No silent merges/deletes, graceful empty/permission states.
- **Phase 5 (Smart Management)**: `ApexCallScreeningService`, blocklist/whitelist, Smart Call Rules, Business CRM, Callback Reminders, Call Analytics. *Criteria*: Screening returns within timeout, emergency safeguard always active.
- **Phase 6 (Security & Polish)**: Keystore AES-256-GCM encryption, Biometric/PIN lock bypassing active/emergency calls, encrypted SAF backup/restore, diagnostics & tests. *Criteria*: Robolectric & JVM tests pass, Play policies verified.

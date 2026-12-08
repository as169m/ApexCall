# Permissions, Android Compatibility, OEM Checklist & Privacy Policy

## 1. Permission & Role Matrix

| Role / Permission | Scope | Justification | Fallback When Unavailable |
|---|---|---|---|
| `RoleManager.ROLE_DIALER` | Default Phone App | Required by Android to bind `InCallService` and render custom call UIs | Falls back to `ACTION_DIAL` handoff and Interactive Simulator |
| `RoleManager.ROLE_CALL_SCREENING` | Call Screening | Required to run `CallScreeningService` for local spam/blocklist filtering | Blocklist stored locally; user guided to enable role in settings |
| `CALL_PHONE` | Runtime | Direct call placement via `TelecomManager.placeCall()` | Opens system dialer with prefilled `tel:` URI |
| `READ_PHONE_STATE` / `READ_PHONE_NUMBERS` | Runtime | Multi-SIM `PhoneAccount` detection and active line info | Defaults to single generic SIM display |
| `ANSWER_PHONE_CALLS` | Runtime | Explicit user-triggered answering when outside `InCallService` | Managed directly via `InCallService` `Call` object |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Runtime | Caller ID resolution, T9 search, contact CRUD | Works offline with raw numbers and local metadata |
| `READ_CALL_LOG` / `WRITE_CALL_LOG` | Runtime | Recents, missed call counts, local analytics | Analytics clearly flags unavailable system history |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Incoming `CallStyle`, ongoing call, missed call, and callback reminders | In-app banners and system call handoff |
| `USE_FULL_SCREEN_INTENT` | Special (API 34+) | Full-screen incoming call UI on locked/off screen | Heads-up `CallStyle` notification with Answer/Decline |
| Photo Picker (`PickVisualMedia`) | Zero-permission | Select caller photos and call wallpapers without broad storage access | Built-in wallpapers & gradients always available |

*Zero prohibited permissions*: Apex Dialer does **not** declare `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`, `SEND_SMS`, or `QUERY_ALL_PACKAGES`.

## 2. Android Version Compatibility Matrix

| Android Version | API | Key Platform Behaviors Handled |
|---|---|---|
| Android 10 | 29 | `RoleManager` introduced for `ROLE_DIALER` & `ROLE_CALL_SCREENING`; cellular call audio restricted |
| Android 11 | 30 | Package visibility `<queries>` required for WhatsApp/SMS; scoped storage enforced |
| Android 12 | 31 | `NotificationCompat.CallStyle`, dynamic Material You colors, exact alarm changes |
| Android 13 | 33 | Runtime `POST_NOTIFICATIONS` permission, Photo Picker backport |
| Android 14 | 34 | `CallEndpoint` audio routing API, `USE_FULL_SCREEN_INTENT` user-revocable toggle, `foregroundServiceType="phoneCall"` |
| Android 15–16+ | 35–36 | Edge-to-edge enforcement, predictive back, strict background activity launch rules |

## 3. OEM Physical Device Testing Checklist

Test actual cellular calls on physical hardware across:
- **Google Pixel**: Baseline AOSP Telecom, `CallEndpoint`, `CallStyle`, locked-screen full-screen intent.
- **Samsung One UI**: Verify Dual SIM `PhoneAccountHandle` labels, Bixby/One UI lock screen coexistence, battery optimization exemption guidance.
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Verify "Show on Lock screen" and "Autostart" user guidance when OEM restricts lock-screen activities.
- **OnePlus / Oppo / Realme (ColorOS / OxygenOS)**: Verify `ROLE_DIALER` persistence across reboots and Bluetooth HFP audio handoff.
- **Vivo (FuntouchOS)** & **Motorola**: Verify `CallScreeningService` latency (<200ms) and VoLTE/Wi-Fi calling capability flags.

## 4. Privacy Policy Draft (Offline-First)

Apex Dialer is designed to operate **100% locally on your device**:
- **No Cloud Uploads**: Your contacts, call logs, private notes, caller photographs, and blocklists are never uploaded to external servers.
- **No Advertisements or Trackers**: Zero ad SDKs, zero analytics telemetry, and zero third-party caller-ID scraping.
- **Encryption**: Private contact notes are encrypted using Android Keystore (AES-256-GCM). Optional backups are encrypted with user-supplied passwords using PBKDF2-HMAC-SHA256 + AES-256-GCM before leaving the app via Android Storage Access Framework.
- **Sanitized Diagnostics**: Exported diagnostics exclude phone numbers, contact names, and call notes by default.
- **Call Recording Transparency**: Apex Dialer honors Android OS restrictions and never fakes two-way call recording via accessibility hacks.

# Apex Dialer – Smart Phone & Call Manager

Apex Dialer is a native, offline-first Android phone dialer and call manager built with Kotlin, Jetpack Compose, Material 3, Room SQLite, Jetpack DataStore, and the official Android Telecom Framework (`InCallService`, `CallScreeningService`, and `RoleManager.ROLE_DIALER`).

## Key Capabilities

- **True Default Dialer Integration**: Registers `ACTION_DIAL` / `tel:` intent filters, requests `RoleManager.ROLE_DIALER`, places outgoing calls via `TelecomManager.placeCall()`, and manages real cellular calls via `ApexInCallService`.
- **Full-Screen Call Interface & Vertical Drag Gesture Engine**: Edge-to-edge incoming, outgoing, ongoing, call-waiting, and conference call screens with 8 customizable gesture styles (Vertical Drag, Dual Vertical Sliders, Horizontal Slider, iPhone-Style Slider, Classic Buttons, Circular Drag, Minimal Gesture, and Accessibility Mode).
- **15 Built-in Premium Call Themes & Theme Designer**: Midnight AMOLED, iOS-inspired Glass, Neon Cyberpunk, Full Portrait, Royal Gold, Ocean Blue, Cosmic Purple, Minimal White, Forest Green, Professional Business, Dynamic Gradient, Cinematic Blur, Futuristic HUD, Retro Classic, and Luxury Black & Silver — plus full customization and JSON import/export.
- **Call Background & Wallpaper Studio**: Built-in art wallpapers, gradients, animated backgrounds, Photo Picker import (`PickVisualMedia`, zero broad storage permissions), brightness/contrast/blur/vignette/tint editing, and durable internal storage.
- **Contact-Specific Themes & Priority Resolution**: Individual Contact > Contact Group > SIM-Specific > Global Default theme resolution.
- **Professional T9 Dial Pad & Dual SIM Support**: Large tactile keypad with 7 layout presets, long-press `0` (`+`), long-press `1` (voicemail), speed dial `2–9`, country codes, clipboard actions, and SIM 1 / SIM 2 `PhoneAccountHandle` routing.
- **Contacts & Call History**: Authoritative integration with `ContactsContract` and `CallLog.Calls`, grouped call logs, duplicate contact detection, VCF export, QR contact payload sharing, and local metadata enrichment.
- **Call Screening, Blocking & Smart Rules**: Fast local `ApexCallScreeningService` supporting number/prefix/international/unknown/private blocking, whitelists, emergency safeguards, and rule automation.
- **Business Call CRM, Notes, Reminders & Call Analytics**: Client/vendor classification, post-call outcomes, encrypted private notes (Android Keystore AES-256-GCM), callback reminders, and interactive visual call analytics with CSV export.
- **Interactive Call Simulator**: Clearly labeled preview environment to test every call state, theme, wallpaper, and gesture style without placing real cellular calls.
- **Offline-First Security & Encrypted Backups**: Biometric/PIN app lock (never blocking active or emergency calls), password-protected PBKDF2 + AES-256-GCM Storage Access Framework backups, and sanitized diagnostics.

## Build & Run

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

See `/docs/ARCHITECTURE.md`, `/docs/DATABASE.md`, and `/docs/PERMISSIONS_OEM_PRIVACY.md` for full diagrams, database ER schema, Android version matrix, OEM testing checklist, and privacy policy draft.

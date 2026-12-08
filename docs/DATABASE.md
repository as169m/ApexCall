# Apex Dialer – Room SQLite Database Schema & ER Diagram

Apex Dialer follows the Android authoritative provider model:
- **System Contacts (`ContactsContract`)** remain the source of truth for device/Google contacts.
- **System Call Log (`CallLog.Calls`)** remains the source of truth for cellular call history.
- **Room Database (`apex_dialer.db`)** stores strictly app-owned customization, metadata, business CRM, screening rules, encrypted notes, themes, wallpapers, reminders, and diagnostics.

## Entity Relationship Overview (31 Normalized Entities)

```text
[contact_metadata] 1---* [contact_notes]
        |          1---1 [contact_themes] ---> [call_themes] 1---* [theme_components]
        |          1---1 [business_contacts]          |
        |          1---1 [favorite_contacts]          +---> [wallpaper_assets]
        |          1---1 [speed_dial_entries]                      |
        |          1---* [contact_group_members] *---1 [contact_groups]
        |                                                          |
[call_metadata] 1---* [call_notes]                   [wallpaper_collections]
        |       1---* [call_outcomes]                         1---* [wallpaper_collection_items]
        +------ 1---* [callback_reminders]

[call_rules] 1---* [call_rule_conditions]
     |       1---* [call_rule_actions]
     +------ 1---* [call_rule_history]

Standalone Operational Tables:
- app_settings            - blocked_numbers         - spam_records
- gesture_configurations  - quick_responses         - sim_preferences
- ringtone_preferences    - recording_metadata      - backup_history
- diagnostic_logs
```

## Schema Design Principles

1. **Stable Keys & Indexes**: Normalized phone numbers (`normalizedNumber`) and `contactLookupKey` are indexed for sub-millisecond incoming call lookups.
2. **Foreign Keys & Cascades**: Child tables (`contact_group_members`, `call_rule_conditions`, `call_rule_actions`, `theme_components`, `wallpaper_collection_items`) use cascading foreign keys to prevent orphaned rows.
3. **Encrypted Sensitive Fields**: `contact_notes.encryptedContent` and `call_notes.encryptedContent` support AES-256-GCM ciphertext backed by Android Keystore when encryption is enabled.
4. **Migration Safety**: Schema version is explicitly tracked and backup archives include `schemaVersion` metadata for safe forward-compatible restores.

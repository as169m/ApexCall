package com.example.apexdialer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.apexdialer.core.database.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactMetaDao {
    @Query("SELECT * FROM contact_metadata ORDER BY displayName ASC")
    fun observeAllMetadata(): Flow<List<ContactMetadataEntity>>

    @Query("SELECT * FROM contact_metadata WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getMetadataByNumber(number: String): ContactMetadataEntity?

    @Query("SELECT * FROM contact_metadata WHERE contactLookupKey = :lookupKey LIMIT 1")
    suspend fun getMetadataByKey(lookupKey: String): ContactMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(entity: ContactMetadataEntity)

    @Query("SELECT * FROM contact_groups ORDER BY isBuiltIn DESC, name ASC")
    fun observeGroups(): Flow<List<ContactGroupEntity>>

    @Query("SELECT * FROM contact_groups")
    suspend fun getAllGroupsSync(): List<ContactGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: ContactGroupEntity): Long

    @Query("DELETE FROM contact_groups WHERE id = :groupId AND isBuiltIn = 0")
    suspend fun deleteCustomGroup(groupId: Long)

    @Query(
        """
        SELECT g.* FROM contact_groups g
        INNER JOIN contact_group_members m ON g.id = m.groupId
        WHERE m.contactLookupKey = :lookupKey
        """
    )
    suspend fun getGroupsForContact(lookupKey: String): List<ContactGroupEntity>

    @Query("SELECT * FROM contact_group_members")
    fun observeGroupMembers(): Flow<List<ContactGroupMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addGroupMember(member: ContactGroupMemberEntity)

    @Query("DELETE FROM contact_group_members WHERE groupId = :groupId AND contactLookupKey = :lookupKey")
    suspend fun removeGroupMember(groupId: Long, lookupKey: String)

    @Query("SELECT * FROM contact_notes WHERE normalizedNumber = :number ORDER BY updatedAt DESC")
    fun observeNotesForNumber(number: String): Flow<List<ContactNoteEntity>>

    @Query("SELECT * FROM contact_notes ORDER BY updatedAt DESC")
    fun observeAllContactNotes(): Flow<List<ContactNoteEntity>>

    @Query("SELECT * FROM contact_notes WHERE normalizedNumber = :number ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestNoteForNumber(number: String): ContactNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContactNote(note: ContactNoteEntity)

    @Query("DELETE FROM contact_notes WHERE id = :id")
    suspend fun deleteContactNote(id: Long)

    @Query("SELECT * FROM contact_themes ORDER BY updatedAt DESC")
    fun observeContactThemes(): Flow<List<ContactThemeEntity>>

    @Query("SELECT * FROM contact_themes WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getContactThemeByNumber(number: String): ContactThemeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContactTheme(entity: ContactThemeEntity)

    @Query("DELETE FROM contact_themes WHERE id = :id")
    suspend fun deleteContactTheme(id: Long)

    @Query("SELECT * FROM favorite_contacts ORDER BY isPinned DESC, sortOrder ASC, displayName ASC")
    fun observeFavorites(): Flow<List<FavoriteContactEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteContactEntity)

    @Query("DELETE FROM favorite_contacts WHERE normalizedNumber = :number")
    suspend fun deleteFavoriteByNumber(number: String)

    @Query("SELECT * FROM speed_dial_entries ORDER BY digit ASC")
    fun observeSpeedDials(): Flow<List<SpeedDialEntryEntity>>

    @Query("SELECT * FROM speed_dial_entries WHERE digit = :digit LIMIT 1")
    suspend fun getSpeedDial(digit: Int): SpeedDialEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeedDial(entry: SpeedDialEntryEntity)

    @Query("DELETE FROM speed_dial_entries WHERE digit = :digit")
    suspend fun deleteSpeedDial(digit: Int)
}

@Dao
interface CallMetaDao {
    @Query("SELECT * FROM call_metadata ORDER BY callTimestamp DESC LIMIT 500")
    fun observeCallMetadata(): Flow<List<CallMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallMetadata(entity: CallMetadataEntity): Long

    @Query("SELECT * FROM call_notes ORDER BY updatedAt DESC")
    fun observeAllCallNotes(): Flow<List<CallNoteEntity>>

    @Query("SELECT * FROM call_notes WHERE normalizedNumber = :number ORDER BY updatedAt DESC")
    fun observeCallNotesForNumber(number: String): Flow<List<CallNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallNote(note: CallNoteEntity)

    @Query("DELETE FROM call_notes WHERE id = :id")
    suspend fun deleteCallNote(id: Long)

    @Query("SELECT * FROM call_outcomes ORDER BY createdAt DESC")
    fun observeCallOutcomes(): Flow<List<CallOutcomeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallOutcome(outcome: CallOutcomeEntity)

    @Query("SELECT * FROM callback_reminders ORDER BY isCompleted ASC, scheduledAt ASC")
    fun observeReminders(): Flow<List<CallbackReminderEntity>>

    @Query("SELECT * FROM callback_reminders WHERE isCompleted = 0 ORDER BY scheduledAt ASC")
    fun observePendingReminders(): Flow<List<CallbackReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: CallbackReminderEntity): Long

    @Query("UPDATE callback_reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setReminderCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM callback_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM business_contacts ORDER BY followUpPending DESC, updatedAt DESC")
    fun observeBusinessContacts(): Flow<List<BusinessContactEntity>>

    @Query("SELECT * FROM business_contacts WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getBusinessContactByNumber(number: String): BusinessContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusinessContact(contact: BusinessContactEntity)

    @Query("DELETE FROM business_contacts WHERE id = :id")
    suspend fun deleteBusinessContact(id: Long)
}

@Dao
interface ScreeningAndRulesDao {
    @Query("SELECT * FROM blocked_numbers ORDER BY createdAt DESC")
    fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>>

    @Query("SELECT * FROM blocked_numbers")
    suspend fun getAllBlockedSync(): List<BlockedNumberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedNumber(entity: BlockedNumberEntity)

    @Query("DELETE FROM blocked_numbers WHERE id = :id")
    suspend fun deleteBlockedNumber(id: Long)

    @Query("DELETE FROM blocked_numbers WHERE pattern = :pattern")
    suspend fun deleteBlockedByPattern(pattern: String)

    @Query("SELECT * FROM spam_records ORDER BY lastSeenAt DESC")
    fun observeSpamRecords(): Flow<List<SpamRecordEntity>>

    @Query("SELECT * FROM spam_records WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getSpamByNumber(number: String): SpamRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpamRecord(entity: SpamRecordEntity)

    @Query("DELETE FROM spam_records WHERE id = :id")
    suspend fun deleteSpamRecord(id: Long)

    @Query("SELECT * FROM call_rules ORDER BY priority ASC, id ASC")
    fun observeCallRules(): Flow<List<CallRuleEntity>>

    @Query("SELECT * FROM call_rules WHERE isEnabled = 1 ORDER BY priority ASC")
    suspend fun getEnabledRulesSync(): List<CallRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCallRule(rule: CallRuleEntity): Long

    @Query("UPDATE call_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setRuleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM call_rules WHERE id = :id")
    suspend fun deleteCallRule(id: Long)

    @Query("SELECT * FROM call_rule_history ORDER BY executedAt DESC LIMIT 100")
    fun observeRuleHistory(): Flow<List<CallRuleHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRuleHistory(entry: CallRuleHistoryEntity)
}

@Dao
interface PersonalizationDao {
    @Query("SELECT * FROM call_themes ORDER BY isBuiltIn DESC, updatedAt DESC")
    fun observeThemes(): Flow<List<CallThemeEntity>>

    @Query("SELECT * FROM call_themes WHERE id = :id LIMIT 1")
    suspend fun getThemeById(id: String): CallThemeEntity?

    @Query("SELECT * FROM call_themes")
    suspend fun getAllThemesSync(): List<CallThemeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTheme(theme: CallThemeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThemes(themes: List<CallThemeEntity>)

    @Query("DELETE FROM call_themes WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomTheme(id: String)

    @Query("SELECT * FROM theme_components WHERE themeId = :themeId")
    fun observeThemeComponents(themeId: String): Flow<List<ThemeComponentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThemeComponent(component: ThemeComponentEntity)

    @Query("SELECT * FROM wallpaper_assets ORDER BY createdAt DESC")
    fun observeWallpapers(): Flow<List<WallpaperAssetEntity>>

    @Query("SELECT * FROM wallpaper_assets WHERE id = :id LIMIT 1")
    suspend fun getWallpaperById(id: String): WallpaperAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallpaper(asset: WallpaperAssetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallpapers(assets: List<WallpaperAssetEntity>)

    @Query("DELETE FROM wallpaper_assets WHERE id = :id")
    suspend fun deleteWallpaper(id: String)

    @Query("SELECT * FROM wallpaper_collections ORDER BY createdAt DESC")
    fun observeWallpaperCollections(): Flow<List<WallpaperCollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallpaperCollection(collection: WallpaperCollectionEntity): Long

    @Query("SELECT * FROM gesture_configurations WHERE id = 1 LIMIT 1")
    fun observeGestureConfig(): Flow<GestureConfigurationEntity?>

    @Query("SELECT * FROM gesture_configurations WHERE id = 1 LIMIT 1")
    suspend fun getGestureConfigSync(): GestureConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGestureConfig(config: GestureConfigurationEntity)

    @Query("SELECT * FROM quick_responses ORDER BY sortOrder ASC, id ASC")
    fun observeQuickResponses(): Flow<List<QuickResponseEntity>>

    @Query("SELECT * FROM quick_responses ORDER BY sortOrder ASC")
    suspend fun getQuickResponsesSync(): List<QuickResponseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuickResponse(response: QuickResponseEntity)

    @Query("DELETE FROM quick_responses WHERE id = :id")
    suspend fun deleteQuickResponse(id: Long)

    @Query("SELECT * FROM sim_preferences ORDER BY slotIndex ASC")
    fun observeSimPreferences(): Flow<List<SimPreferenceEntity>>

    @Query("SELECT * FROM sim_preferences WHERE accountId = :accountId LIMIT 1")
    suspend fun getSimPreference(accountId: String): SimPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSimPreference(pref: SimPreferenceEntity)

    @Query("SELECT * FROM ringtone_preferences")
    fun observeRingtonePreferences(): Flow<List<RingtonePreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRingtonePreference(pref: RingtonePreferenceEntity)
}

@Dao
interface SystemMetaDao {
    @Query("SELECT * FROM app_settings")
    fun observeAppSettings(): Flow<List<AppSettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)

    @Query("SELECT * FROM backup_history ORDER BY createdAt DESC")
    fun observeBackupHistory(): Flow<List<BackupHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupHistory(entry: BackupHistoryEntity)

    @Query("SELECT * FROM diagnostic_logs ORDER BY createdAt DESC LIMIT 120")
    fun observeDiagnosticLogs(): Flow<List<DiagnosticLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosticLog(entry: DiagnosticLogEntity)

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearDiagnosticLogs()

    @Query("SELECT * FROM recording_metadata ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<RecordingMetadataEntity>>
}

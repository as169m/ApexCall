package com.example.apexdialer.core.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val settingKey: String,
    val settingValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contact_metadata",
    indices = [
        Index(value = ["normalizedNumber"]),
        Index(value = ["contactLookupKey"], unique = true)
    ]
)
data class ContactMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactLookupKey: String,
    val displayName: String,
    val normalizedNumber: String,
    val category: String = "Personal", // Personal, Business, Family, VIP, Vendor, Client
    val companyName: String = "",
    val jobTitle: String = "",
    val preferredSimId: String? = null,
    val fullScreenPhotoPath: String? = null,
    val customLabel: String = "",
    val isPrivateProtected: Boolean = false,
    val isWhitelisted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contact_groups",
    indices = [Index(value = ["name"], unique = true)]
)
data class ContactGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val iconName: String = "group",
    val assignedThemeId: String? = null,
    val preferredSimId: String? = null,
    val isProtected: Boolean = false,
    val isBuiltIn: Boolean = false
)

@Entity(
    tableName = "contact_group_members",
    primaryKeys = ["groupId", "contactLookupKey"],
    foreignKeys = [
        ForeignKey(
            entity = ContactGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["contactLookupKey"])]
)
data class ContactGroupMemberEntity(
    val groupId: Long,
    val contactLookupKey: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contact_notes",
    indices = [Index(value = ["normalizedNumber"]), Index(value = ["contactLookupKey"])]
)
data class ContactNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactLookupKey: String,
    val normalizedNumber: String,
    val encryptedContent: String,
    val isEncrypted: Boolean = true,
    val showOnCallScreen: Boolean = true,
    val hideOnLockScreen: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contact_themes",
    indices = [Index(value = ["normalizedNumber"], unique = true)]
)
data class ContactThemeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactLookupKey: String,
    val normalizedNumber: String,
    val contactDisplayName: String = "",
    val themeId: String,
    val incomingPhotoPath: String? = null,
    val outgoingPhotoPath: String? = null,
    val ongoingPhotoPath: String? = null,
    val customAccentHex: String? = null,
    val customGestureStyle: String? = null,
    val customRingtoneUri: String? = null,
    val customVibrationPattern: String? = null,
    val customFontName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorite_contacts",
    indices = [Index(value = ["normalizedNumber"], unique = true)]
)
data class FavoriteContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactLookupKey: String,
    val displayName: String,
    val normalizedNumber: String,
    val photoUri: String? = null,
    val groupTag: String = "Pinned",
    val preferredSimId: String? = null,
    val isPinned: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "speed_dial_entries",
    indices = [Index(value = ["digit"], unique = true)]
)
data class SpeedDialEntryEntity(
    @PrimaryKey val digit: Int, // 2..9 (1 reserved for voicemail)
    val contactLookupKey: String,
    val displayName: String,
    val normalizedNumber: String,
    val preferredSimId: String? = null
)

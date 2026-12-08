package com.example.apexdialer.core.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "call_metadata",
    indices = [Index(value = ["normalizedNumber"]), Index(value = ["callTimestamp"])]
)
data class CallMetadataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val systemCallLogId: Long? = null,
    val normalizedNumber: String,
    val contactName: String = "",
    val callType: String, // INCOMING, OUTGOING, MISSED, REJECTED, BLOCKED
    val durationSeconds: Long = 0,
    val simSlotLabel: String = "SIM 1",
    val category: String = "Personal", // Personal, Business
    val outcomeTag: String? = null,
    val callTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "call_notes",
    indices = [Index(value = ["normalizedNumber"]), Index(value = ["callTimestamp"])]
)
data class CallNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callMetadataId: Long? = null,
    val normalizedNumber: String,
    val contactName: String = "",
    val encryptedContent: String,
    val isEncrypted: Boolean = true,
    val callTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "call_outcomes",
    indices = [Index(value = ["normalizedNumber"])]
)
data class CallOutcomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val contactName: String,
    val outcomeLabel: String,
    val projectName: String = "",
    val followUpRequired: Boolean = false,
    val notes: String = "",
    val isCustomLabel: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "callback_reminders",
    indices = [Index(value = ["scheduledAt"]), Index(value = ["isCompleted"])]
)
data class CallbackReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val contactName: String,
    val note: String = "",
    val scheduledAt: Long,
    val recurrenceRule: String = "NONE", // NONE, DAILY, WEEKLY
    val isCompleted: Boolean = false,
    val isBusinessFollowUp: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "business_contacts",
    indices = [Index(value = ["normalizedNumber"], unique = true)]
)
data class BusinessContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactLookupKey: String,
    val displayName: String,
    val normalizedNumber: String,
    val companyName: String = "",
    val roleType: String = "Client", // Client, Vendor, Partner, Lead
    val projectName: String = "",
    val lastOutcome: String = "New inquiry",
    val followUpPending: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_numbers",
    indices = [Index(value = ["pattern"], unique = true)]
)
data class BlockedNumberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String, // exact number, prefix like "+1800*", or "INTERNATIONAL"
    val matchType: String = "EXACT", // EXACT, PREFIX, INTERNATIONAL, UNKNOWN, PRIVATE
    val displayName: String = "",
    val reason: String = "Unwanted caller",
    val action: String = "REJECT", // REJECT, SILENCE, DISALLOW
    val expiresAt: Long? = null, // null = permanent
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "spam_records",
    indices = [Index(value = ["normalizedNumber"])]
)
data class SpamRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedNumber: String,
    val label: String = "User Reported Spam",
    val reportSource: String = "Local", // Local, UserImport
    val blockCount: Int = 1,
    val lastSeenAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_rules")
data class CallRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val priority: Int = 10,
    val isEnabled: Boolean = true,
    val conditionSummary: String,
    val actionSummary: String,
    val conditionType: String, // UNKNOWN_CALLER, CONTACT_GROUP, TIME_WINDOW, NUMBER_PREFIX, SIM_SLOT, REPEATED_CALLER
    val conditionValue: String,
    val actionType: String, // ALLOW, SILENCE, REJECT, APPLY_THEME, CREATE_REMINDER, FLAG_FOLLOWUP
    val actionValue: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "call_rule_conditions",
    foreignKeys = [
        ForeignKey(
            entity = CallRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ruleId"])]
)
data class CallRuleConditionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val field: String,
    val operator: String,
    val value: String
)

@Entity(
    tableName = "call_rule_actions",
    foreignKeys = [
        ForeignKey(
            entity = CallRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ruleId"])]
)
data class CallRuleActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val actionType: String,
    val actionPayload: String
)

@Entity(
    tableName = "call_rule_history",
    indices = [Index(value = ["executedAt"])]
)
data class CallRuleHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val ruleName: String,
    val callerLabel: String,
    val actionTaken: String,
    val executedAt: Long = System.currentTimeMillis()
)

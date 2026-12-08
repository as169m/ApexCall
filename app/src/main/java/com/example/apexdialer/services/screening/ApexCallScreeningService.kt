package com.example.apexdialer.services.screening

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.apexdialer.ApexApplication
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.BlockedNumberEntity
import com.example.apexdialer.core.database.entities.CallRuleEntity
import com.example.apexdialer.core.database.entities.CallRuleHistoryEntity
import com.example.apexdialer.core.database.entities.DiagnosticLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar

enum class ScreeningDecisionType { ALLOW, SILENCE, REJECT, DISALLOW }

data class ScreeningDecision(
    val type: ScreeningDecisionType,
    val reason: String,
    val matchedRuleId: Long? = null,
    val matchedRuleName: String? = null
)

/**
 * Pure, testable local call screening & Smart Rule evaluator.
 */
object LocalScreeningEvaluator {
    fun evaluate(
        rawNumber: String?,
        isKnownContact: Boolean,
        isWhitelisted: Boolean,
        contactGroups: List<String>,
        blockedNumbers: List<BlockedNumberEntity>,
        rules: List<CallRuleEntity>,
        blockUnknown: Boolean,
        blockPrivate: Boolean,
        blockInternational: Boolean,
        currentHour24: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        nowMillis: Long = System.currentTimeMillis()
    ): ScreeningDecision {
        val normalized = PhoneUtils.normalizeNumber(rawNumber)

        // Emergency safeguard: NEVER block or silence emergency numbers
        if (PhoneUtils.isEmergencyNumber(normalized)) {
            return ScreeningDecision(ScreeningDecisionType.ALLOW, "Emergency safeguard")
        }

        // Whitelist safeguard
        if (isWhitelisted) {
            return ScreeningDecision(ScreeningDecisionType.ALLOW, "Whitelisted contact")
        }

        // Smart Call Rules (sorted by priority ascending; ALLOW rules like Family run first)
        for (rule in rules.filter { it.isEnabled }.sortedBy { it.priority }) {
            val matched = when (rule.conditionType) {
                "CONTACT_GROUP" -> contactGroups.any { it.equals(rule.conditionValue, ignoreCase = true) }
                "UNKNOWN_CALLER" -> !isKnownContact
                "NUMBER_PREFIX" -> normalized.startsWith(PhoneUtils.normalizeNumber(rule.conditionValue))
                "TIME_WINDOW" -> !isKnownContact && isInTimeWindow(currentHour24, rule.conditionValue)
                else -> false
            }
            if (matched) {
                when (rule.actionType) {
                    "ALLOW" -> return ScreeningDecision(ScreeningDecisionType.ALLOW, rule.name, rule.id, rule.name)
                    "SILENCE" -> return ScreeningDecision(ScreeningDecisionType.SILENCE, rule.name, rule.id, rule.name)
                    "REJECT" -> return ScreeningDecision(ScreeningDecisionType.REJECT, rule.name, rule.id, rule.name)
                }
            }
        }

        // Private / hidden numbers
        if (normalized.isEmpty()) {
            return if (blockPrivate) {
                ScreeningDecision(ScreeningDecisionType.REJECT, "Private/hidden number blocked")
            } else {
                ScreeningDecision(ScreeningDecisionType.ALLOW, "Allowed private number")
            }
        }

        // Explicit blocklist entries (exact, prefix, international)
        val activeBlocks = blockedNumbers.filter { it.expiresAt == null || it.expiresAt > nowMillis }
        for (entry in activeBlocks) {
            val match = when (entry.matchType) {
                "EXACT" -> PhoneUtils.lastDigitsKey(entry.pattern) == PhoneUtils.lastDigitsKey(normalized) &&
                    PhoneUtils.lastDigitsKey(entry.pattern).isNotEmpty()
                "PREFIX" -> normalized.startsWith(PhoneUtils.normalizeNumber(entry.pattern.removeSuffix("*")))
                "INTERNATIONAL" -> normalized.startsWith("+") && !normalized.startsWith("+1")
                else -> false
            }
            if (match) {
                val decision = when (entry.action) {
                    "SILENCE" -> ScreeningDecisionType.SILENCE
                    "DISALLOW" -> ScreeningDecisionType.DISALLOW
                    else -> ScreeningDecisionType.REJECT
                }
                return ScreeningDecision(decision, entry.reason)
            }
        }

        if (blockInternational && normalized.startsWith("+") && !normalized.startsWith("+1")) {
            return ScreeningDecision(ScreeningDecisionType.SILENCE, "International pattern silenced")
        }

        if (blockUnknown && !isKnownContact) {
            return ScreeningDecision(ScreeningDecisionType.SILENCE, "Unknown caller silenced")
        }

        return ScreeningDecision(ScreeningDecisionType.ALLOW, "Allowed")
    }

    private fun isInTimeWindow(hour24: Int, window: String): Boolean {
        val parts = window.split("-")
        if (parts.size != 2) return false
        val start = parts[0].substringBefore(":").toIntOrNull() ?: return false
        val end = parts[1].substringBefore(":").toIntOrNull() ?: return false
        return if (start <= end) {
            hour24 in start until end
        } else {
            hour24 >= start || hour24 < end
        }
    }
}

/**
 * Android CallScreeningService executing fast local spam/block/rule screening well within Android's 5s timeout.
 */
class ApexCallScreeningService : CallScreeningService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            callDetails.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val normalized = PhoneUtils.normalizeNumber(rawNumber)
        val container = (applicationContext as? ApexApplication)?.container

        if (container == null) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        scope.launch {
            val decision = withTimeoutOrNull(1800L) {
                val contact = container.contactRepository.lookupContactByNumber(rawNumber)
                val meta = container.database.contactMetaDao().getMetadataByNumber(normalized)
                val groups = (contact?.lookupKey ?: meta?.contactLookupKey)?.let { key ->
                    container.database.contactMetaDao().getGroupsForContact(key).map { it.name }
                }.orEmpty()
                val blocked = container.database.screeningAndRulesDao().getAllBlockedSync()
                val rules = container.database.screeningAndRulesDao().getEnabledRulesSync()
                val prefs = container.preferencesRepository.preferencesFlow.first()

                LocalScreeningEvaluator.evaluate(
                    rawNumber = rawNumber,
                    isKnownContact = contact != null || meta != null,
                    isWhitelisted = meta?.isWhitelisted == true,
                    contactGroups = groups,
                    blockedNumbers = blocked,
                    rules = rules,
                    blockUnknown = prefs.blockUnknownNumbers,
                    blockPrivate = prefs.blockPrivateNumbers,
                    blockInternational = prefs.blockInternationalNumbers
                )
            } ?: ScreeningDecision(ScreeningDecisionType.ALLOW, "Fallback allow (timeout safeguard)")

            val builder = CallResponse.Builder()
            when (decision.type) {
                ScreeningDecisionType.ALLOW -> {
                    builder.setDisallowCall(false).setRejectCall(false).setSkipNotification(false)
                }
                ScreeningDecisionType.SILENCE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        builder.setSilenceCall(true)
                    }
                    builder.setDisallowCall(false).setRejectCall(false)
                }
                ScreeningDecisionType.REJECT -> {
                    builder.setDisallowCall(true).setRejectCall(true).setSkipNotification(true)
                }
                ScreeningDecisionType.DISALLOW -> {
                    builder.setDisallowCall(true).setRejectCall(false).setSkipNotification(true)
                }
            }

            respondToCall(callDetails, builder.build())

            if (decision.matchedRuleId != null && decision.matchedRuleName != null) {
                container.database.screeningAndRulesDao().insertRuleHistory(
                    CallRuleHistoryEntity(
                        ruleId = decision.matchedRuleId,
                        ruleName = decision.matchedRuleName,
                        callerLabel = if (normalized.isEmpty()) "Private" else "Incoming caller",
                        actionTaken = decision.type.name
                    )
                )
            }
            if (decision.type != ScreeningDecisionType.ALLOW) {
                container.database.systemMetaDao().insertDiagnosticLog(
                    DiagnosticLogEntity(
                        level = "INFO",
                        component = "CallScreeningService",
                        sanitizedMessage = "Screened incoming call: ${decision.type.name} (${decision.reason})"
                    )
                )
            }
        }
    }
}

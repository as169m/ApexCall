package com.example

import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.BlockedNumberEntity
import com.example.apexdialer.core.database.entities.CallRuleEntity
import com.example.apexdialer.feature.incall.GestureEngineMath
import com.example.apexdialer.feature.incall.VerticalGestureOutcome
import com.example.apexdialer.services.screening.LocalScreeningEvaluator
import com.example.apexdialer.services.screening.ScreeningDecisionType
import org.junit.Assert.*
import org.junit.Test

class ApexDialerUnitTest {

    // ---- Gesture Engine State Machine Tests ----

    @Test
    fun `vertical drag up past threshold answers ringing call`() {
        val outcome = GestureEngineMath.evaluateVerticalRelease(
            offsetY = -220f,
            maxTravelPx = 300f,
            velocityY = 0f,
            activationThreshold = 0.68f,
            velocityThresholdPx = 1200f,
            invertDirection = false,
            isCallStillRinging = true,
            alreadyTriggered = false
        )
        assertEquals(VerticalGestureOutcome.ANSWER, outcome)
    }

    @Test
    fun `vertical drag down past threshold declines ringing call`() {
        val outcome = GestureEngineMath.evaluateVerticalRelease(
            offsetY = 230f,
            maxTravelPx = 300f,
            velocityY = 0f,
            activationThreshold = 0.68f,
            velocityThresholdPx = 1200f,
            invertDirection = false,
            isCallStillRinging = true,
            alreadyTriggered = false
        )
        assertEquals(VerticalGestureOutcome.DECLINE, outcome)
    }

    @Test
    fun `vertical drag below threshold cancels cleanly`() {
        val outcome = GestureEngineMath.evaluateVerticalRelease(
            offsetY = -120f,
            maxTravelPx = 300f,
            velocityY = -200f,
            activationThreshold = 0.68f,
            velocityThresholdPx = 1200f,
            invertDirection = false,
            isCallStillRinging = true,
            alreadyTriggered = false
        )
        assertEquals(VerticalGestureOutcome.NONE, outcome)
    }

    @Test
    fun `inverted vertical direction flips answer and decline`() {
        val outcome = GestureEngineMath.evaluateVerticalRelease(
            offsetY = 240f,
            maxTravelPx = 300f,
            velocityY = 0f,
            activationThreshold = 0.68f,
            velocityThresholdPx = 1200f,
            invertDirection = true,
            isCallStillRinging = true,
            alreadyTriggered = false
        )
        assertEquals(VerticalGestureOutcome.ANSWER, outcome)
    }

    @Test
    fun `accidental micro-flick rejected when displacement below minimum guard`() {
        val outcome = GestureEngineMath.evaluateVerticalRelease(
            offsetY = -30f,
            maxTravelPx = 300f,
            velocityY = -2500f,
            activationThreshold = 0.68f,
            velocityThresholdPx = 1200f,
            invertDirection = false,
            isCallStillRinging = true,
            alreadyTriggered = false
        )
        assertEquals(VerticalGestureOutcome.NONE, outcome)
    }

    @Test
    fun `duplicate trigger lock and non-ringing call guard prevent double action`() {
        assertEquals(
            VerticalGestureOutcome.NONE,
            GestureEngineMath.evaluateVerticalRelease(
                offsetY = -290f, maxTravelPx = 300f, velocityY = -1800f,
                activationThreshold = 0.65f, velocityThresholdPx = 1200f,
                invertDirection = false, isCallStillRinging = true, alreadyTriggered = true
            )
        )
        assertEquals(
            VerticalGestureOutcome.NONE,
            GestureEngineMath.evaluateVerticalRelease(
                offsetY = -290f, maxTravelPx = 300f, velocityY = -1800f,
                activationThreshold = 0.65f, velocityThresholdPx = 1200f,
                invertDirection = false, isCallStillRinging = false, alreadyTriggered = false
            )
        )
    }

    @Test
    fun `horizontal swipe right answers and left declines`() {
        assertEquals(
            VerticalGestureOutcome.ANSWER,
            GestureEngineMath.evaluateHorizontalRelease(
                offsetX = 240f, maxTravelPx = 300f, velocityX = 0f,
                activationThreshold = 0.68f, velocityThresholdPx = 1200f,
                isCallStillRinging = true, alreadyTriggered = false
            )
        )
        assertEquals(
            VerticalGestureOutcome.DECLINE,
            GestureEngineMath.evaluateHorizontalRelease(
                offsetX = -240f, maxTravelPx = 300f, velocityX = 0f,
                activationThreshold = 0.68f, velocityThresholdPx = 1200f,
                isCallStillRinging = true, alreadyTriggered = false
            )
        )
    }

    // ---- Local Call Screening & Smart Rule Evaluator Tests ----

    @Test
    fun `emergency numbers are always allowed regardless of blocks or rules`() {
        val blocks = listOf(
            BlockedNumberEntity(pattern = "911", matchType = "EXACT", action = "REJECT")
        )
        val decision = LocalScreeningEvaluator.evaluate(
            rawNumber = "911",
            isKnownContact = false,
            isWhitelisted = false,
            contactGroups = emptyList(),
            blockedNumbers = blocks,
            rules = emptyList(),
            blockUnknown = true,
            blockPrivate = true,
            blockInternational = true
        )
        assertEquals(ScreeningDecisionType.ALLOW, decision.type)
    }

    @Test
    fun `priority allow rule for Family overrides night silence rule`() {
        val rules = listOf(
            CallRuleEntity(
                id = 1, name = "Always Allow Family", priority = 1, isEnabled = true,
                conditionSummary = "Group: Family", actionSummary = "Allow",
                conditionType = "CONTACT_GROUP", conditionValue = "Family", actionType = "ALLOW"
            ),
            CallRuleEntity(
                id = 2, name = "Night Silence", priority = 5, isEnabled = true,
                conditionSummary = "22:00-07:00", actionSummary = "Silence",
                conditionType = "TIME_WINDOW", conditionValue = "22:00-07:00", actionType = "SILENCE"
            )
        )
        val decision = LocalScreeningEvaluator.evaluate(
            rawNumber = "+14155550199",
            isKnownContact = false,
            isWhitelisted = false,
            contactGroups = listOf("Family"),
            blockedNumbers = emptyList(),
            rules = rules,
            blockUnknown = true,
            blockPrivate = false,
            blockInternational = false,
            currentHour24 = 23
        )
        assertEquals(ScreeningDecisionType.ALLOW, decision.type)
    }

    @Test
    fun `prefix block rejects matching telemarketer and ignores expired temporary block`() {
        val now = 1_700_000_000_000L
        val blocks = listOf(
            BlockedNumberEntity(pattern = "+1800*", matchType = "PREFIX", action = "REJECT", reason = "Toll-free spam"),
            BlockedNumberEntity(pattern = "+14155550100", matchType = "EXACT", action = "REJECT", expiresAt = now - 60_000L)
        )
        val teleDecision = LocalScreeningEvaluator.evaluate(
            rawNumber = "+1 (800) 555-9999",
            isKnownContact = false,
            isWhitelisted = false,
            contactGroups = emptyList(),
            blockedNumbers = blocks,
            rules = emptyList(),
            blockUnknown = false,
            blockPrivate = false,
            blockInternational = false,
            nowMillis = now
        )
        assertEquals(ScreeningDecisionType.REJECT, teleDecision.type)

        val expiredDecision = LocalScreeningEvaluator.evaluate(
            rawNumber = "+14155550100",
            isKnownContact = true,
            isWhitelisted = false,
            contactGroups = emptyList(),
            blockedNumbers = blocks,
            rules = emptyList(),
            blockUnknown = false,
            blockPrivate = false,
            blockInternational = false,
            nowMillis = now
        )
        assertEquals(ScreeningDecisionType.ALLOW, expiredDecision.type)
    }

    // ---- PhoneUtils Tests ----

    @Test
    fun `phone utils normalize, T9 match, format duration, and redact logs`() {
        assertEquals("+14158903341", PhoneUtils.normalizeNumber(" +1 (415) 890-3341 "))
        assertEquals("4158903341", PhoneUtils.lastDigitsKey("+1 (415) 890-3341", 10))
        assertTrue(PhoneUtils.matchesT9("Elena Vance", "+14158903341", "35362"))
        assertTrue(PhoneUtils.matchesT9("Elena Vance", "+14158903341", "38"))
        assertTrue(PhoneUtils.isEmergencyNumber("112"))
        assertEquals("02:05", PhoneUtils.formatDuration(125))
        assertEquals("1h 1m 5s", PhoneUtils.formatDurationReadable(3665))
        assertEquals(
            "Dialing [REDACTED_NUMBER] now",
            PhoneUtils.sanitizeForLogs("Dialing +1 (415) 890-3341 now")
        )
    }
}

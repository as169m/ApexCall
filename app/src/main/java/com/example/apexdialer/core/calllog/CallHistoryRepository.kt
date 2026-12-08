package com.example.apexdialer.core.calllog

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.example.apexdialer.core.common.PhoneUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class CallRecordType { INCOMING, OUTGOING, MISSED, REJECTED, BLOCKED, UNKNOWN }

data class CallLogEntry(
    val id: Long,
    val number: String,
    val normalizedNumber: String,
    val cachedName: String?,
    val photoUri: String?,
    val type: CallRecordType,
    val timestamp: Long,
    val durationSeconds: Long,
    val simAccountId: String?,
    val simLabel: String
)

data class GroupedCallLog(
    val key: String,
    val latest: CallLogEntry,
    val entries: List<CallLogEntry>
) {
    val count: Int get() = entries.size
}

data class CallAnalyticsSummary(
    val isPermissionAvailable: Boolean,
    val totalCalls: Int,
    val incomingCalls: Int,
    val outgoingCalls: Int,
    val missedCalls: Int,
    val rejectedCalls: Int,
    val blockedCalls: Int,
    val totalTalkSeconds: Long,
    val averageDurationSeconds: Long,
    val longestCallSeconds: Long,
    val topContactsByDuration: List<Pair<String, Long>>,
    val hourlyCounts: List<Int>, // 24 slots
    val dailyVolume7d: List<Pair<String, Int>>,
    val simCounts: Map<String, Int>,
    val peakHour: Int
)

class CallHistoryRepository(private val context: Context) {

    fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    suspend fun loadRecentCalls(limit: Int = 250): List<CallLogEntry> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()
        val list = mutableListOf<CallLogEntry>()
        try {
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.CACHED_PHOTO_URI,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.PHONE_ACCOUNT_ID
            )
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { c ->
                var count = 0
                while (c.moveToNext() && count < limit) {
                    val id = c.getLong(0)
                    val number = c.getString(1).orEmpty()
                    val name = c.getString(2)
                    val photo = c.getString(3)
                    val rawType = c.getInt(4)
                    val date = c.getLong(5)
                    val duration = c.getLong(6)
                    val simId = c.getString(7)

                    val type = when (rawType) {
                        CallLog.Calls.INCOMING_TYPE -> CallRecordType.INCOMING
                        CallLog.Calls.OUTGOING_TYPE -> CallRecordType.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallRecordType.MISSED
                        CallLog.Calls.REJECTED_TYPE -> CallRecordType.REJECTED
                        CallLog.Calls.BLOCKED_TYPE -> CallRecordType.BLOCKED
                        else -> CallRecordType.UNKNOWN
                    }
                    val simLabel = when {
                        simId.isNullOrBlank() -> "SIM 1"
                        simId.endsWith("2") || simId.contains("sim2", ignoreCase = true) -> "SIM 2"
                        else -> "SIM 1"
                    }
                    list.add(
                        CallLogEntry(
                            id = id,
                            number = number,
                            normalizedNumber = PhoneUtils.normalizeNumber(number),
                            cachedName = name?.takeIf { it.isNotBlank() },
                            photoUri = photo,
                            type = type,
                            timestamp = date,
                            durationSeconds = duration,
                            simAccountId = simId,
                            simLabel = simLabel
                        )
                    )
                    count++
                }
            }
        } catch (_: Throwable) {
            return@withContext emptyList()
        }
        list
    }

    fun groupConsecutiveCalls(entries: List<CallLogEntry>): List<GroupedCallLog> {
        if (entries.isEmpty()) return emptyList()
        val result = mutableListOf<GroupedCallLog>()
        var currentGroup = mutableListOf(entries.first())

        for (i in 1 until entries.size) {
            val prev = currentGroup.first()
            val item = entries[i]
            val sameNumber = prev.normalizedNumber.isNotEmpty() && prev.normalizedNumber == item.normalizedNumber
            val withinSameWindow = kotlin.math.abs(prev.timestamp - item.timestamp) < 6 * 3600_000L
            if (sameNumber && withinSameWindow && prev.type == item.type) {
                currentGroup.add(item)
            } else {
                result.add(GroupedCallLog("${prev.id}_${currentGroup.size}", prev, currentGroup.toList()))
                currentGroup = mutableListOf(item)
            }
        }
        result.add(GroupedCallLog("${currentGroup.first().id}_${currentGroup.size}", currentGroup.first(), currentGroup.toList()))
        return result
    }

    suspend fun deleteCallEntry(id: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(id.toString())
            ) > 0
        }.getOrDefault(false)
    }

    suspend fun clearAllCallHistory(): Boolean = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) return@withContext false
        runCatching {
            context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null) >= 0
        }.getOrDefault(false)
    }

    fun computeAnalytics(entries: List<CallLogEntry>, daysWindow: Int = 30): CallAnalyticsSummary {
        val perm = hasReadPermission()
        val cutoff = System.currentTimeMillis() - daysWindow * 86_400_000L
        val filtered = entries.filter { it.timestamp >= cutoff }

        val incoming = filtered.count { it.type == CallRecordType.INCOMING }
        val outgoing = filtered.count { it.type == CallRecordType.OUTGOING }
        val missed = filtered.count { it.type == CallRecordType.MISSED }
        val rejected = filtered.count { it.type == CallRecordType.REJECTED }
        val blocked = filtered.count { it.type == CallRecordType.BLOCKED }

        val connected = filtered.filter { it.durationSeconds > 0 }
        val totalTalk = connected.sumOf { it.durationSeconds }
        val avgTalk = if (connected.isNotEmpty()) totalTalk / connected.size else 0L
        val longest = connected.maxOfOrNull { it.durationSeconds } ?: 0L

        val topContacts = filtered
            .groupBy { it.cachedName ?: PhoneUtils.formatDisplayNumber(it.number) }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        val hourly = IntArray(24)
        val cal = Calendar.getInstance()
        filtered.forEach {
            cal.timeInMillis = it.timestamp
            hourly[cal.get(Calendar.HOUR_OF_DAY)]++
        }
        val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 12

        val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val dailyMap = LinkedHashMap<String, Int>()
        val nowCal = Calendar.getInstance()
        for (i in 6 downTo 0) {
            val c = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
            val label = dayLabels[c.get(Calendar.DAY_OF_WEEK) - 1]
            dailyMap[label] = 0
        }
        val sevenDaysAgo = System.currentTimeMillis() - 7 * 86_400_000L
        filtered.filter { it.timestamp >= sevenDaysAgo }.forEach {
            cal.timeInMillis = it.timestamp
            val label = dayLabels[cal.get(Calendar.DAY_OF_WEEK) - 1]
            if (dailyMap.containsKey(label)) {
                dailyMap[label] = (dailyMap[label] ?: 0) + 1
            }
        }

        val simCounts = filtered.groupingBy { it.simLabel }.eachCount()

        return CallAnalyticsSummary(
            isPermissionAvailable = perm,
            totalCalls = filtered.size,
            incomingCalls = incoming,
            outgoingCalls = outgoing,
            missedCalls = missed,
            rejectedCalls = rejected,
            blockedCalls = blocked,
            totalTalkSeconds = totalTalk,
            averageDurationSeconds = avgTalk,
            longestCallSeconds = longest,
            topContactsByDuration = topContacts,
            hourlyCounts = hourly.toList(),
            dailyVolume7d = dailyMap.entries.map { it.key to it.value },
            simCounts = simCounts,
            peakHour = peakHour
        )
    }

    fun exportCsv(entries: List<CallLogEntry>): String = buildString {
        appendLine("Timestamp,Contact,Number,Type,DurationSeconds,SIM")
        entries.forEach { e ->
            val safeName = (e.cachedName ?: "").replace(",", " ")
            appendLine("${e.timestamp},\"$safeName\",\"${e.number}\",${e.type.name},${e.durationSeconds},${e.simLabel}")
        }
    }
}

package com.example.apexdialer.core.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.example.R
import com.example.apexdialer.ApexApplication
import com.example.apexdialer.core.telecom.ApexCallState
import com.example.apexdialer.core.telecom.AudioRouteType
import com.example.apexdialer.core.telecom.CallSession
import com.example.apexdialer.feature.incall.CallActivity

class CallNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_INCOMING = "apex_incoming_calls"
        const val CHANNEL_ONGOING = "apex_ongoing_calls"
        const val CHANNEL_MISSED = "apex_missed_calls"
        const val CHANNEL_REMINDERS = "apex_callback_reminders"
        const val NOTIF_ID_ACTIVE_CALL = 4101
        const val NOTIF_ID_MISSED_CALL = 4102

        const val ACTION_ANSWER = "com.example.apexdialer.ACTION_ANSWER"
        const val ACTION_DECLINE = "com.example.apexdialer.ACTION_DECLINE"
        const val ACTION_HANGUP = "com.example.apexdialer.ACTION_HANGUP"
        const val ACTION_TOGGLE_MUTE = "com.example.apexdialer.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.apexdialer.ACTION_TOGGLE_SPEAKER"
        const val EXTRA_CALL_ID = "extra_call_id"
    }

    private val nm = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val incoming = NotificationChannel(
            CHANNEL_INCOMING,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen and heads-up notifications for incoming cellular calls"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active call status, duration, mute and speaker controls"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val missed = NotificationChannel(
            CHANNEL_MISSED,
            "Missed Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts for missed calls with quick callback actions"
        }
        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Callback & Follow-Up Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled callback and business follow-up alerts"
        }
        nm?.createNotificationChannels(listOf(incoming, ongoing, missed, reminders))
    }

    fun buildCallNotification(
        session: CallSession,
        isMuted: Boolean,
        isSpeaker: Boolean
    ): Notification {
        createChannels()
        val isIncoming = session.state == ApexCallState.RINGING
        val channelId = if (isIncoming) CHANNEL_INCOMING else CHANNEL_ONGOING

        val contentIntent = PendingIntent.getActivity(
            context,
            100,
            Intent(context, CallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val person = Person.Builder()
            .setName(session.displayName.ifBlank { session.formattedNumber })
            .setImportant(true)
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(if (isIncoming) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_LOW)

        if (isIncoming) {
            val answerPi = actionIntent(ACTION_ANSWER, session.callId, 101)
            val declinePi = actionIntent(ACTION_DECLINE, session.callId, 102)
            builder.setStyle(NotificationCompat.CallStyle.forIncomingCall(person, declinePi, answerPi))
            builder.setFullScreenIntent(contentIntent, true)
        } else {
            val hangupPi = actionIntent(ACTION_HANGUP, session.callId, 103)
            val mutePi = actionIntent(ACTION_TOGGLE_MUTE, session.callId, 104)
            val speakerPi = actionIntent(ACTION_TOGGLE_SPEAKER, session.callId, 105)
            builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(person, hangupPi))
            builder.addAction(
                android.R.drawable.ic_lock_silent_mode,
                if (isMuted) "Unmute" else "Mute",
                mutePi
            )
            builder.addAction(
                android.R.drawable.ic_lock_silent_mode_off,
                if (isSpeaker) "Earpiece" else "Speaker",
                speakerPi
            )
            if (session.connectedAtMillis != null) {
                builder.setUsesChronometer(true)
                builder.setWhen(session.connectedAtMillis)
            }
        }
        return builder.build()
    }

    fun showCallNotification(session: CallSession, isMuted: Boolean, isSpeaker: Boolean) {
        runCatching {
            nm?.notify(NOTIF_ID_ACTIVE_CALL, buildCallNotification(session, isMuted, isSpeaker))
        }
    }

    fun cancelCallNotification() {
        runCatching { nm?.cancel(NOTIF_ID_ACTIVE_CALL) }
    }

    fun showMissedCallNotification(callerName: String, phoneNumber: String) {
        createChannels()
        val openApp = PendingIntent.getActivity(
            context,
            200,
            context.packageManager.getLaunchIntentForPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(android.R.drawable.stat_notify_missed_call)
            .setContentTitle("Missed call")
            .setContentText("$callerName ($phoneNumber)")
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        runCatching { nm?.notify(NOTIF_ID_MISSED_CALL + phoneNumber.hashCode().and(0xFF), notif) }
    }

    fun showReminderNotification(reminderId: Long, contactName: String, phoneNumber: String, note: String) {
        createChannels()
        val openApp = PendingIntent.getActivity(
            context,
            300 + reminderId.toInt(),
            context.packageManager.getLaunchIntentForPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = buildString {
            append(contactName.ifBlank { phoneNumber })
            if (note.isNotBlank()) append(" — $note")
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Callback Reminder")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        runCatching { nm?.notify(5000 + reminderId.toInt(), notif) }
    }

    private fun actionIntent(action: String, callId: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_CALL_ID, callId)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as? ApexApplication)?.container ?: return
        val callId = intent.getStringExtra(CallNotificationManager.EXTRA_CALL_ID)
            ?: container.callStateManager.uiState.value.primaryCall?.callId
            ?: return

        when (intent.action) {
            CallNotificationManager.ACTION_ANSWER -> container.callActionHandler.answer(callId)
            CallNotificationManager.ACTION_DECLINE -> container.callActionHandler.reject(callId)
            CallNotificationManager.ACTION_HANGUP -> container.callActionHandler.disconnect(callId)
            CallNotificationManager.ACTION_TOGGLE_MUTE -> {
                val muted = container.callStateManager.uiState.value.isMuted
                container.callActionHandler.setMuted(!muted)
            }
            CallNotificationManager.ACTION_TOGGLE_SPEAKER -> {
                val isSpk = container.callStateManager.uiState.value.activeAudioRoute == AudioRouteType.SPEAKER
                container.callActionHandler.selectRoute(
                    if (isSpk) AudioRouteType.EARPIECE else AudioRouteType.SPEAKER
                )
            }
        }
    }
}

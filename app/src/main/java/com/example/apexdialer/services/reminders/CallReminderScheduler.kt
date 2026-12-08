package com.example.apexdialer.services.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.apexdialer.ApexApplication

class CallReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun scheduleReminder(reminderId: Long, contactName: String, phoneNumber: String, note: String, triggerAtMillis: Long) {
        val intent = Intent(context, CallbackReminderReceiver::class.java).apply {
            putExtra("reminder_id", reminderId)
            putExtra("contact_name", contactName)
            putExtra("phone_number", phoneNumber)
            putExtra("note", note)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancelReminder(reminderId: Long) {
        val intent = Intent(context, CallbackReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager?.cancel(pi)
        }
    }
}

class CallbackReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as? ApexApplication)?.container ?: return
        val id = intent.getLongExtra("reminder_id", 1L)
        val name = intent.getStringExtra("contact_name").orEmpty()
        val number = intent.getStringExtra("phone_number").orEmpty()
        val note = intent.getStringExtra("note").orEmpty()
        container.callNotificationManager.showReminderNotification(id, name, number, note)
    }
}

package com.example.apexdialer.core.permissions

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class CapabilityStatus(
    val isDefaultDialer: Boolean,
    val isCallScreeningApp: Boolean,
    val canUseFullScreenIntent: Boolean,
    val hasCallPhone: Boolean,
    val hasReadPhoneState: Boolean,
    val hasAnswerCalls: Boolean,
    val hasReadContacts: Boolean,
    val hasWriteContacts: Boolean,
    val hasReadCallLog: Boolean,
    val hasWriteCallLog: Boolean,
    val hasNotifications: Boolean,
    val callRecordingSupported: Boolean = false,
    val callRecordingReason: String = "Android 10+ restricts cellular voice audio capture for third-party dialers. Apex Dialer does not use accessibility hacks or misleading microphone-only recordings."
) {
    val corePermissionsGrantedCount: Int
        get() = listOf(
            isDefaultDialer, hasCallPhone, hasReadPhoneState, hasReadContacts,
            hasReadCallLog, hasNotifications
        ).count { it }
}

class RoleAndPermissionManager(private val context: Context) {

    fun isDefaultDialer(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                rm?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else {
                val tm = context.getSystemService(TelecomManager::class.java)
                tm?.defaultDialerPackage == context.packageName
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun isCallScreeningRoleHeld(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun createRequestDefaultDialerIntent(): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    rm.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else null
            } else {
                @Suppress("DEPRECATION")
                Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                    putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun createRequestCallScreeningIntent(): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                } else null
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    fun canUseFullScreenIntent(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.canUseFullScreenIntent() ?: true
        } else {
            true
        }
    }

    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun requiredRuntimePermissions(): Array<String> = buildList {
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.WRITE_CONTACTS)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.WRITE_CALL_LOG)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.READ_PHONE_NUMBERS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun getCapabilityStatus(): CapabilityStatus {
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else true

        val hasAnswer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            hasPermission(Manifest.permission.ANSWER_PHONE_CALLS)
        } else true

        return CapabilityStatus(
            isDefaultDialer = isDefaultDialer(),
            isCallScreeningApp = isCallScreeningRoleHeld(),
            canUseFullScreenIntent = canUseFullScreenIntent(),
            hasCallPhone = hasPermission(Manifest.permission.CALL_PHONE),
            hasReadPhoneState = hasPermission(Manifest.permission.READ_PHONE_STATE),
            hasAnswerCalls = hasAnswer,
            hasReadContacts = hasPermission(Manifest.permission.READ_CONTACTS),
            hasWriteContacts = hasPermission(Manifest.permission.WRITE_CONTACTS),
            hasReadCallLog = hasPermission(Manifest.permission.READ_CALL_LOG),
            hasWriteCallLog = hasPermission(Manifest.permission.WRITE_CALL_LOG),
            hasNotifications = hasNotif
        )
    }
}

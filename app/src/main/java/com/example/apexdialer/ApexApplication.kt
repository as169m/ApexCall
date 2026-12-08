package com.example.apexdialer

import android.app.Application
import android.content.Context
import com.example.apexdialer.core.calllog.CallHistoryRepository
import com.example.apexdialer.core.contacts.ContactRepository
import com.example.apexdialer.core.database.ApexDatabase
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.datastore.AppPreferencesRepository
import com.example.apexdialer.core.notifications.CallNotificationManager
import com.example.apexdialer.core.permissions.RoleAndPermissionManager
import com.example.apexdialer.core.security.KeystoreCryptoManager
import com.example.apexdialer.core.security.PinLockManager
import com.example.apexdialer.core.security.WallpaperStorageManager
import com.example.apexdialer.core.telecom.CallActionHandler
import com.example.apexdialer.core.telecom.CallStateManager
import com.example.apexdialer.core.telecom.CallThemeResolver
import com.example.apexdialer.core.telecom.PhoneAccountRepository
import com.example.apexdialer.core.telecom.TelecomRepository
import com.example.apexdialer.services.reminders.CallReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ApexContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ApexDatabase = ApexDatabase.getInstance(appContext)
    val preferencesRepository: AppPreferencesRepository = AppPreferencesRepository(appContext)
    val roleAndPermissionManager: RoleAndPermissionManager = RoleAndPermissionManager(appContext)
    val cryptoManager: KeystoreCryptoManager = KeystoreCryptoManager()
    val pinLockManager: PinLockManager = PinLockManager(appContext)
    val wallpaperStorageManager: WallpaperStorageManager = WallpaperStorageManager(appContext)
    val contactRepository: ContactRepository = ContactRepository(appContext)
    val callHistoryRepository: CallHistoryRepository = CallHistoryRepository(appContext)
    val phoneAccountRepository: PhoneAccountRepository = PhoneAccountRepository(appContext)
    val telecomRepository: TelecomRepository = TelecomRepository(appContext, phoneAccountRepository)
    val callStateManager: CallStateManager = CallStateManager()
    val callActionHandler: CallActionHandler = CallActionHandler(callStateManager)
    val callNotificationManager: CallNotificationManager = CallNotificationManager(appContext)
    val callThemeResolver: CallThemeResolver = CallThemeResolver(database, preferencesRepository)
    val reminderScheduler: CallReminderScheduler = CallReminderScheduler(appContext)
}

class ApexApplication : Application() {
    lateinit var container: ApexContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = ApexContainer(this)
        container.callNotificationManager.createChannels()
        appScope.launch {
            ApexSeedData.ensureSeeded(container.database)
        }
    }
}

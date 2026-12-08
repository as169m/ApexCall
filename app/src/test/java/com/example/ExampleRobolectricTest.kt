package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.apexdialer.core.database.ApexDatabase
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.database.entities.ContactGroupEntity
import com.example.apexdialer.core.database.entities.ContactGroupMemberEntity
import com.example.apexdialer.core.database.entities.ContactThemeEntity
import com.example.apexdialer.core.database.entities.SimPreferenceEntity
import com.example.apexdialer.core.datastore.AppPreferencesRepository
import com.example.apexdialer.core.security.EncryptedBackupEngine
import com.example.apexdialer.core.security.PinLockManager
import com.example.apexdialer.core.telecom.CallThemeResolver
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Apex Dialer", appName)
    }

    @Test
    fun `encrypted backup engine round-trips AES-256-GCM and rejects wrong password`() {
        val payload = JSONObject().apply {
            put("globalThemeId", "theme_cyberpunk_hud")
            put("count", 42)
        }.toString()

        val encrypted = EncryptedBackupEngine.encryptArchive(payload, "SecretPass#2026")
        assertFalse(encrypted.contains("theme_cyberpunk_hud"))

        val decrypted = EncryptedBackupEngine.decryptArchive(encrypted, "SecretPass#2026")
        assertTrue(decrypted.isSuccess)
        assertEquals("theme_cyberpunk_hud", decrypted.getOrThrow().getString("globalThemeId"))
        assertEquals(42, decrypted.getOrThrow().getInt("count"))

        val wrongPass = EncryptedBackupEngine.decryptArchive(encrypted, "WrongPassword")
        assertTrue(wrongPass.isFailure)

        val exportedTheme = JSONObject(
            EncryptedBackupEngine.exportThemeJson(
                id = "custom_1",
                name = "Royal Aurora",
                primaryHex = "#2563EB",
                secondaryHex = "#7C3AED",
                bgStartHex = "#0B1120",
                bgEndHex = "#1E1B4B",
                gestureStyle = "VERTICAL_DRAG",
                dimAlpha = 0.4f,
                blurDp = 8f
            )
        )
        assertFalse(exportedTheme.getBoolean("includesPersonalMedia"))
    }

    @Test
    fun `pin lock manager hashes and verifies pins locally`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pinManager = PinLockManager(context)
        pinManager.clearPin()
        assertFalse(pinManager.hasPin())

        pinManager.setPin("2580")
        assertTrue(pinManager.hasPin())
        assertTrue(pinManager.verifyPin("2580"))
        assertFalse(pinManager.verifyPin("1234"))

        pinManager.clearPin()
        assertFalse(pinManager.hasPin())
    }

    @Test
    fun `call theme resolver enforces Contact over Group over SIM over Global priority`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ApexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            ApexSeedData.ensureSeeded(db)
            val prefs = AppPreferencesRepository(context)
            prefs.setGlobalThemeId("theme_midnight_amoled")
            val resolver = CallThemeResolver(db, prefs)

            // Tier 4: Global fallback
            assertEquals("theme_midnight_amoled", resolver.resolveTheme("+15550001111", "k1", "sim_1").id)

            // Tier 3: SIM override
            db.personalizationDao().upsertSimPreference(
                SimPreferenceEntity(
                    accountId = "sim_1", slotIndex = 0, customName = "Work",
                    accentColorHex = "#2563EB", assignedThemeId = "theme_executive_slate"
                )
            )
            assertEquals("theme_executive_slate", resolver.resolveTheme("+15550001111", "k1", "sim_1").id)

            // Tier 2: Group override beats SIM
            val groupId = db.contactMetaDao().upsertGroup(
                ContactGroupEntity(name = "VIPTest", colorHex = "#F59E0B", assignedThemeId = "theme_royal_gold")
            )
            db.contactMetaDao().addGroupMember(ContactGroupMemberEntity(groupId = groupId, contactLookupKey = "k1"))
            assertEquals("theme_royal_gold", resolver.resolveTheme("+15550001111", "k1", "sim_1").id)

            // Tier 1: Individual Contact override beats Group & SIM
            db.contactMetaDao().upsertContactTheme(
                ContactThemeEntity(
                    contactLookupKey = "k1",
                    normalizedNumber = "+15550001111",
                    contactDisplayName = "Elena",
                    themeId = "theme_cyberpunk_hud"
                )
            )
            assertEquals("theme_cyberpunk_hud", resolver.resolveTheme("+15550001111", "k1", "sim_1").id)
        } finally {
            db.close()
        }
    }
}

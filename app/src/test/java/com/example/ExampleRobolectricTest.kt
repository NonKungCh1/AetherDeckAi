package com.example

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppNotificationHelper
import com.example.data.local.OmniDatabase
import com.example.data.local.OmniSeeds
import com.example.data.local.SecureKeyVault
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun `notification helper creates all three channels safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = AppNotificationHelper(context)
        helper.ensureChannels()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            assertNotNull(nm.getNotificationChannel(AppNotificationHelper.CHANNEL_AI_REPLIES))
            assertNotNull(nm.getNotificationChannel(AppNotificationHelper.CHANNEL_SKILL_IMPORTS))
            assertNotNull(nm.getNotificationChannel(AppNotificationHelper.CHANNEL_MCP_STATUS))
        }
        // Calling notify without crashing even when POST_NOTIFICATIONS is not granted
        helper.notifyAiReplyFinished("Test", "Preview")
        helper.notifySkillImport("Skills", "Imported 1")
        helper.notifyMcpStatusChanged("GitHub MCP", "Connected")
    }

    @Test
    fun `database seeds default providers and keeps built-in skills empty`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            OmniDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            db.ensureSeeded()
            val providers = db.providerDao().getAllOnce()
            val skills = db.skillDao().getAllOnce()
            assertEquals(OmniSeeds.defaultProviders().size, providers.size)
            assertTrue("Expected no bundled built-in skills", skills.none { it.isBuiltIn })
        } finally {
            db.close()
        }
    }

    @Test
    fun `secure key vault handles missing keystore gracefully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = SecureKeyVault(context)
        assertFalse(vault.hasSecret("nonexistent_slot"))
        vault.removeSecret("nonexistent_slot")
    }

    @Test
    fun `main activity launches without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }

    @Test
    fun `cloud vault crypto encrypts and isolates per user`() {
        val secret = "sk-test-1234567890-abcdef"
        val encrypted = com.example.data.sync.CloudVaultCrypto.encrypt("user_alpha", secret)
        assertNotNull(encrypted)
        assertEquals(
            secret,
            com.example.data.sync.CloudVaultCrypto.decrypt("user_alpha", encrypted!!.cipherText, encrypted.iv)
        )
        // Different user UID must not decrypt another user's ciphertext
        assertEquals(
            null,
            com.example.data.sync.CloudVaultCrypto.decrypt("user_beta", encrypted.cipherText, encrypted.iv)
        )
    }
}

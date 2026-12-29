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
            assertNotNull(nm.getNotificationChannel(AppNotificationHelper.CHANNEL_APP_UPDATES))
        }
        // Calling notify without crashing even when POST_NOTIFICATIONS is not granted
        helper.notifyAiReplyFinished("Test", "Preview")
        helper.notifySkillImport("Skills", "Imported 1")
        helper.notifyMcpStatusChanged("GitHub MCP", "Connected")
        helper.notifyUpdateAvailable("1.10.0-bata", "Bug fixes")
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

    @Test
    fun `update manager validates repo slugs and https allowlist`() {
        val manager = com.example.data.remote.AppUpdateManager
        assertEquals("NonKungCh" to "AetherDeckAi", manager.normalizeRepoSlug("NonKungCh/AetherDeckAi"))
        assertEquals("NonKungCh" to "AetherDeckAi", manager.normalizeRepoSlug("https://github.com/NonKungCh/AetherDeckAi/releases"))
        assertEquals(null, manager.normalizeRepoSlug(""))
        assertEquals(null, manager.normalizeRepoSlug("https://evil.com/NonKungCh/AetherDeckAi"))
        assertEquals(null, manager.normalizeRepoSlug("../secret/repo"))

        val hosts = setOf("github.com", ".githubusercontent.com")
        assertTrue(manager.isAllowedHttpsUrl("https://github.com/a/b/releases/download/v2/app.apk", hosts))
        assertTrue(manager.isAllowedHttpsUrl("https://objects.githubusercontent.com/asset/app.apk", hosts))
        assertFalse(manager.isAllowedHttpsUrl("http://github.com/a/b/app.apk", hosts))
        assertFalse(manager.isAllowedHttpsUrl("https://github.com.evil.com/app.apk", hosts))
    }

    @Test
    fun `update manager compares beta and release versions accurately`() {
        val manager = com.example.data.remote.AppUpdateManager
        assertEquals(0, manager.compareVersions("2.3.0-bata", "v2.3.0-bata"))
        assertTrue(manager.compareVersions("2.3.0-bata", "2.3.0") > 0)
        assertTrue(manager.compareVersions("2.3.0-bata", "2.3.1-bata") > 0)
        assertTrue(manager.compareVersions("2.3.0-bata", "2.4.0-bata") > 0)
        assertTrue(manager.compareVersions("2.3.0-bata", "2.2.0-bata") < 0)
        assertEquals("2.3.1-bata", BuildConfig.VERSION_NAME)
    }

    @Test
    fun `quota tracker parses retry-after and duration reset headers`() {
        val tracker = com.example.data.remote.ProviderQuotaTracker
        val now = 1_700_000_000_000L
        assertEquals(now + 45_000L, tracker.parseResetToEpochMs("45", now))
        assertEquals(now + 90_000L, tracker.parseResetToEpochMs("1m30s", now))
        assertEquals(now + 3_600_000L, tracker.parseResetToEpochMs("1h", now))
        assertEquals(now + 500L, tracker.parseResetToEpochMs("500ms", now))
    }

    @Test
    fun `ollama normalizer fixes common 100_2_2 typo and missing scheme`() {
        val client = com.example.data.remote.AiClient()
        assertEquals("http://10.0.2.2:11434", client.normalizeOllamaBaseUrl("100.2.2:11434"))
        assertEquals("http://10.0.2.2:11434", client.normalizeOllamaBaseUrl("http://100.2.2:11434/api/tags"))
        assertEquals("http://192.168.1.50:11434", client.normalizeOllamaBaseUrl("192.168.1.50:11434/"))
    }
}

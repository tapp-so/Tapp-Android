package com.example.tapp

import android.provider.Settings
import com.example.tapp.dependencies.Dependencies
import com.example.tapp.models.Affiliate
import com.example.tapp.models.Environment
import com.example.tapp.services.affiliate.AffiliateServiceFactory
import com.example.tapp.services.network.NetworkManager
import com.example.tapp.testing.FakeAndroidKeyStore
import com.example.tapp.testing.FakeTappBackend
import com.example.tapp.testing.MainLooper
import com.example.tapp.utils.InternalConfiguration
import com.example.tapp.utils.KeystoreUtils
import com.example.tapp.utils.TappConfiguration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartConfigurationTest {
    private val config = TappConfiguration("auth", Environment.SANDBOX, "tapp", Affiliate.ADJUST)
    private lateinit var keystore: KeystoreUtils
    private lateinit var engine: TappEngine

    @Before
    fun setUp() {
        FakeAndroidKeyStore.install()
        FakeTappBackend.install()
        FakeTappBackend.reset()
        FakeTappBackend.enqueue("secrets", FakeTappBackend.json(200, """{"secret":"fresh"}"""))
        val context = RuntimeEnvironment.getApplication()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device")
        keystore = KeystoreUtils(context)
        val dependencies = Dependencies(context, keystore, NetworkManager(), AffiliateServiceFactory)
        engine = TappEngine(dependencies)
        dependencies.tappInstance = engine
        keystore.saveConfig(
            InternalConfiguration(
                config.authToken, config.env, config.tappToken, config.affiliate,
                context.packageName, appToken = "cached", androidId = "device"
            )
        )
    }

    @Test
    fun `handleEvent before start without configuration ignores repeated calls`() {
        keystore.clearConfig()

        engine.handleEvent("first")
        engine.handleEvent("second")

        assertNull(keystore.getConfig())
        assertEquals(0, engine.dependencies.affiliateServices.size)
    }

    @Test
    fun `handleEvent before start ignores a cached affiliate that is unavailable`() {
        val cached = keystore.getConfig()!!.copy(affiliate = Affiliate.APPSFLYER)
        keystore.saveConfig(cached)

        engine.handleEvent("event")

        assertEquals(cached, keystore.getConfig())
        assertEquals(0, engine.dependencies.affiliateServices.size)
    }

    @Test
    fun `unchanged configuration reuses cached app token`() {
        engine.start(config)
        MainLooper.idle()
        assertEquals("cached", keystore.getConfig()!!.appToken)
        assertEquals(0, FakeTappBackend.count("secrets"))
    }

    @Test
    fun `environment change refreshes app token`() = assertRefresh(config.copy(env = Environment.PRODUCTION))

    @Test
    fun `auth token change refreshes app token`() = assertRefresh(config.copy(authToken = "new-auth"))

    @Test
    fun `tapp token change refreshes app token`() = assertRefresh(config.copy(tappToken = "new-tapp"))

    @Test
    fun `affiliate change refreshes app token`() = assertRefresh(config.copy(affiliate = Affiliate.APPSFLYER))

    @Test
    fun `late secrets response cannot restore previous configuration`() {
        val original = keystore.getConfig()!!.copy(appToken = null)
        keystore.saveConfig(original)
        var result: Result<Unit>? = null
        engine.secrets { result = it }
        val updated = original.copy(authToken = "new-auth")
        keystore.saveConfig(updated)

        MainLooper.awaitUntil("secrets response") { result != null }
        assertEquals(updated, keystore.getConfig())
    }

    private fun assertRefresh(updated: TappConfiguration) {
        engine.start(updated)
        assertNull(keystore.getConfig()!!.appToken)
        MainLooper.awaitUntil("replacement app token") { keystore.getConfig()?.appToken == "fresh" }
        assertEquals(1, FakeTappBackend.count("secrets"))
    }
}

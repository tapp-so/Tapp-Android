package com.example.tapp.services.affiliate.adjust

import com.adjust.sdk.AdjustEvent
import com.adjust.sdk.LogLevel
import com.example.tapp.models.Environment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdjustAffiliateServiceTest {
    @Test
    fun adjustLogsAreSuppressedInProductionAndVerboseInSandbox() {
        assertEquals(LogLevel.SUPPRESS, adjustLogLevel(Environment.PRODUCTION))
        assertEquals(LogLevel.VERBOSE, adjustLogLevel(Environment.SANDBOX))
    }

    @Test
    fun productionLogThresholdExceedsAllAndroidLogPriorities() {
        assertTrue(adjustLogLevel(Environment.PRODUCTION).androidLogLevel > android.util.Log.ASSERT)
    }

    @Test
    fun verificationUsesTransactionIdAsPurchaseToken() {
        val purchase = createPlayStorePurchase(transactionId = "test-token", productId = "monthly")

        assertEquals("monthly", purchase.productId)
        assertEquals("test-token", purchase.purchaseToken)
    }

    @Test
    fun repeatedInitializationOnlySubmitsWhenTokenOrEnvironmentChanges() {
        val initialization = AdjustInitialization()
        var calls = 0
        fun start(token: String, environment: Environment) =
            initialization.initialize(token, environment) { calls++; true }

        assertTrue(start("first", Environment.SANDBOX))
        assertTrue(start("first", Environment.SANDBOX))
        assertEquals(1, calls)
        assertTrue(start("second", Environment.SANDBOX))
        assertTrue(start("second", Environment.PRODUCTION))
        assertEquals(3, calls)
    }

    @Test
    fun richEventKeepsItsFieldsAndQueuePositionUntilInitializationSucceeds() {
        val initialization = AdjustInitialization()
        val sent = mutableListOf<String>()
        val parameters = mutableMapOf("level" to "one")
        lateinit var received: AdjustEvent
        initialization.performWhenInitialized { sent.add("before") }
        initialization.trackEvent(
            "abc123", 4.5, "EUR", parameters, mapOf("type" to "sale"), "order", "callback"
        ) {
            received = it
            sent.add(it.eventToken)
        }
        parameters.clear()
        initialization.performWhenInitialized { sent.add("after") }
        initialization.initialize("first", Environment.SANDBOX) { false }
        assertTrue(sent.isEmpty())

        initialization.initialize("first", Environment.SANDBOX) { true }
        assertEquals(listOf("before", "abc123", "after"), sent)
        assertEquals(4.5, received.revenue, 0.0)
        assertEquals("EUR", received.currency)
        assertEquals(mapOf("level" to "one"), received.callbackParameters)
        assertEquals(mapOf("type" to "sale"), received.partnerParameters)
        assertEquals("order", received.deduplicationId)
        assertEquals("callback", received.callbackId)
    }

    @Test
    fun invalidEventsAreSkippedAndParameterOnlyEventsSubmitImmediatelyWhenReady() {
        val initialization = AdjustInitialization()
        val sent = mutableListOf<AdjustEvent>()
        initialization.trackEvent("  ") { sent.add(it) }
        initialization.trackEvent("abc123", revenue = 1.0) { sent.add(it) }
        initialization.initialize("first", Environment.SANDBOX) { true }
        initialization.trackEvent("abc123", 1.0, " ") { sent.add(it) }
        assertTrue(sent.isEmpty())

        initialization.trackEvent("abc123", callbackParameters = mapOf("level" to "two")) { sent.add(it) }
        assertEquals(mapOf("level" to "two"), sent.single().callbackParameters)
        assertEquals(null, sent.single().revenue)
    }

    @Test
    fun eventsWaitForSuccessfulInitializationAndFlushOnceInOrder() {
        val initialization = AdjustInitialization()
        val sent = mutableListOf<Int>()

        initialization.performWhenInitialized { sent.add(1) }
        assertFalse(initialization.initialize("first", Environment.SANDBOX) { false })
        initialization.performWhenInitialized { sent.add(2) }
        assertTrue(sent.isEmpty())

        assertTrue(initialization.initialize("first", Environment.SANDBOX) {
            assertTrue(sent.isEmpty())
            true
        })
        assertEquals(listOf(1, 2), sent)
        initialization.performWhenInitialized { sent.add(3) }
        assertEquals(listOf(1, 2, 3), sent)
        assertTrue(initialization.initialize("second", Environment.SANDBOX) { true })
        assertEquals(listOf(1, 2, 3), sent)
    }

    @Test
    fun pendingEventsKeepOnlyTheNewestHundred() {
        val initialization = AdjustInitialization()
        val sent = mutableListOf<Int>()
        repeat(103) { id -> initialization.performWhenInitialized { sent.add(id) } }

        initialization.initialize("first", Environment.SANDBOX) { true }

        assertEquals((3..102).toList(), sent)
    }

    @Test
    fun failedInitializationCanBeRetried() {
        val initialization = AdjustInitialization()
        assertFalse(initialization.initialize("first", Environment.SANDBOX) { false })
        assertTrue(initialization.initialize("first", Environment.SANDBOX) { true })
        assertTrue(initialization.initialize("first", Environment.SANDBOX) { error("Repeated initialization") })
    }
}

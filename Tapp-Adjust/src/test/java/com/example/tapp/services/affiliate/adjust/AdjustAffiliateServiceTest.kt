package com.example.tapp.services.affiliate.adjust

import com.adjust.sdk.LogLevel
import com.example.tapp.models.Environment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdjustAffiliateServiceTest {
    @Test
    fun adjustLogsAreSuppressedInProductionAndVerboseInSandbox() {
        assertEquals(LogLevel.SUPRESS, adjustLogLevel(Environment.PRODUCTION))
        assertEquals(LogLevel.VERBOSE, adjustLogLevel(Environment.SANDBOX))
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

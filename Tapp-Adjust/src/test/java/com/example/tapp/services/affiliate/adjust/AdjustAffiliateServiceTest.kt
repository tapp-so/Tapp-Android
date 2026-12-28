package com.example.tapp.services.affiliate.adjust

import com.example.tapp.models.Environment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdjustAffiliateServiceTest {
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
    fun failedInitializationCanBeRetried() {
        val initialization = AdjustInitialization()
        assertFalse(initialization.initialize("first", Environment.SANDBOX) { false })
        assertTrue(initialization.initialize("first", Environment.SANDBOX) { true })
        assertTrue(initialization.initialize("first", Environment.SANDBOX) { error("Repeated initialization") })
    }
}

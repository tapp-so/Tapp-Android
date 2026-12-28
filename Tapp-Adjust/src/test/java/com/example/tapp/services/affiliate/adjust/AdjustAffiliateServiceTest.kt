package com.example.tapp.services.affiliate.adjust

import org.junit.Assert.assertEquals
import org.junit.Test

class AdjustAffiliateServiceTest {
    @Test
    fun verificationUsesTransactionIdAsPurchaseToken() {
        val purchase = createPlayStorePurchase(transactionId = "test-token", productId = "monthly")

        assertEquals("monthly", purchase.productId)
        assertEquals("test-token", purchase.purchaseToken)
    }
}

package com.refguard.app

import com.refguard.app.domain.MismatchStatus
import com.refguard.app.domain.ProtectionAction
import com.refguard.app.domain.RiskLevel
import com.refguard.app.edge.LocalEdgeClassifier
import com.refguard.app.history.InvestigationHistoryManager
import com.refguard.app.util.UpiAppLauncher
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalEdgeClassifierTest {

    @Test
    fun `cashback inversion URI produces CRITICAL and DISCOURAGE_PROCEED`() {
        val req = ScanRequest(
            ContentType.TEXT,
            "Congratulations! You won Rs 3,450 scratch card reward: upi://pay?pa=claim@paytm&am=3450"
        )
        val result = LocalEdgeClassifier.classify(req)

        assertEquals(RiskLevel.CRITICAL, result.riskLevel)
        assertEquals(ProtectionAction.DISCOURAGE_PROCEED, result.protectionAction)
        assertEquals(MismatchStatus.DETECTED, result.mismatchStatus)
        assertEquals("claim@paytm", result.recipientVpa)
        assertEquals("upi://pay?pa=claim@paytm&am=3450", result.rawUri)
    }

    @Test
    fun `credential harvesting with remote access app is flagged CRITICAL or HIGH`() {
        val req = ScanRequest(
            ContentType.SMS_TEXT,
            "Urgent verification: your account blocked tonight 9:30, download anydesk and enter upi pin"
        )
        val result = LocalEdgeClassifier.classify(req)

        assertTrue(
            "Expected HIGH or CRITICAL for remote-access + PIN lure, got ${result.riskLevel}",
            result.riskLevel == RiskLevel.CRITICAL || result.riskLevel == RiskLevel.HIGH
        )
        assertTrue(result.signals.any { it.startsWith("credential_harvesting_") })
    }

    @Test
    fun `suspicious top level domain increases threat score`() {
        val req = ScanRequest(
            ContentType.URL,
            "Urgent verification for KYC expired at https://bank-kyc-update.xyz/login"
        )
        val result = LocalEdgeClassifier.classify(req)

        assertTrue(result.signals.contains("suspicious_tld_domain"))
        assertTrue(result.riskScore >= 60)
    }

    @Test
    fun `legitimate merchant URI stays SAFE and preserves rawUri`() {
        val req = ScanRequest(
            ContentType.UPI_URI,
            "upi://pay?pa=swiggy@icici&pn=Swiggy&am=249.00&cu=INR"
        )
        val result = LocalEdgeClassifier.classify(req)

        assertEquals(RiskLevel.SAFE, result.riskLevel)
        assertEquals(ProtectionAction.ALLOW, result.protectionAction)
        assertEquals(MismatchStatus.NOT_DETECTED, result.mismatchStatus)
        assertEquals("upi://pay?pa=swiggy@icici&pn=Swiggy&am=249.00&cu=INR", result.rawUri)
    }

    @Test
    fun `UpiAppLauncher only permits upi pay and upi collect URIs`() {
        assertNotNull(UpiAppLauncher.extractSafeUpiUri("upi://pay?pa=shop@okaxis&am=100"))
        assertNotNull(UpiAppLauncher.extractSafeUpiUri("upi://collect?pa=shop@okaxis&am=100"))
        assertNull(UpiAppLauncher.extractSafeUpiUri("https://evil.example/pay"))
        assertNull(UpiAppLauncher.extractSafeUpiUri("javascript:alert(1)"))
        assertNull(UpiAppLauncher.extractSafeUpiUri("file:///etc/passwd"))
        assertNull(UpiAppLauncher.extractSafeUpiUri(null))
    }

    @Test
    fun `InvestigationHistoryManager saves deduplicates and clears in-memory history`() {
        val manager = InvestigationHistoryManager(null)
        val first = LocalEdgeClassifier.classify(
            ScanRequest(ContentType.UPI_URI, "upi://pay?pa=shop@okaxis&am=100")
        )
        val second = LocalEdgeClassifier.classify(
            ScanRequest(ContentType.TEXT, "Claim reward: upi://pay?pa=fraud@ybl&am=500")
        )

        manager.saveInvestigation(first)
        manager.saveInvestigation(second)
        manager.saveInvestigation(first)

        val items = manager.getHistory()
        assertEquals(2, items.size)
        assertEquals(first.scanId, items[0].scanId)
        assertFalse(items.any { it.title.contains("Claim reward") })

        manager.clearHistory()
        assertTrue(manager.getHistory().isEmpty())
    }
}

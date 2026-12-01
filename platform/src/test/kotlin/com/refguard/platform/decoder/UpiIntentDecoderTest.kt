package com.refguard.platform.decoder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiIntentDecoderTest {

    @Test
    fun `decode extracts embedded upi pay link inside surrounding scam SMS and flags inversion`() {
        val sms = "Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000"
        val result = UpiIntentDecoder.decode(sms)

        assertNotNull("Expected embedded upi://pay link to be decoded", result)
        assertEquals("x@ybl", result?.payeeVpa)
        assertEquals(5000.0, result?.amount ?: 0.0, 0.001)
        assertTrue("Expected outbound debit flag", result?.isCollectOrDebit == true)
        assertTrue("Expected intent inversion for refund claim + upi://pay", result?.hasIntentInversion == true)
    }

    @Test
    fun `decode handles trailing punctuation on embedded upi link`() {
        val sms = "Tap here to claim reward (upi://pay?pa=fraud@okaxis&am=999)."
        val result = UpiIntentDecoder.decode(sms)

        assertNotNull(result)
        assertEquals("fraud@okaxis", result?.payeeVpa)
        assertEquals(999.0, result?.amount ?: 0.0, 0.001)
        assertEquals("upi://pay?pa=fraud@okaxis&am=999", result?.rawUri)
        assertTrue(result?.hasIntentInversion == true)
    }

    @Test
    fun `decode does not flag genuine electricity bill payment URI as intent inversion`() {
        val uri = "upi://pay?pa=bescom@icici&pn=Electricity%20Bill&am=1450"
        val result = UpiIntentDecoder.decode(uri)

        assertNotNull(result)
        assertEquals("bescom@icici", result?.payeeVpa)
        assertEquals("Electricity Bill", result?.payeeName)
        assertEquals(1450.0, result?.amount ?: 0.0, 0.001)
        assertFalse("Genuine electricity bill URI must not trigger intent inversion", result?.hasIntentInversion == true)
    }

    @Test
    fun `decode valid merchant UPI URI extracts all fields cleanly`() {
        val uri = "upi://pay?pa=merchant@okaxis&pn=SuperStore&am=500.00&cu=INR&tn=Order%20Payment&mc=5411&tr=TX123"
        val result = UpiIntentDecoder.decode(uri)

        assertNotNull(result)
        assertEquals("merchant@okaxis", result?.payeeVpa)
        assertEquals("SuperStore", result?.payeeName)
        assertEquals(500.0, result?.amount ?: 0.0, 0.001)
        assertEquals("INR", result?.currency)
        assertEquals("Order Payment", result?.transactionNote)
        assertEquals("5411", result?.merchantCode)
        assertEquals("TX123", result?.transactionRef)
        assertTrue(result?.isCollectOrDebit == true)
        assertFalse(result?.hasIntentInversion == true)
    }

    @Test
    fun `decode upi collect URI sets outbound collect flag`() {
        val uri = "upi://collect?pa=winner@ybl&pn=Cashback&am=1500"
        val result = UpiIntentDecoder.decode(uri)

        assertNotNull(result)
        assertEquals("winner@ybl", result?.payeeVpa)
        assertTrue(result?.isCollectOrDebit == true)
        assertTrue(result?.hasIntentInversion == true)
    }

    @Test
    fun `decode standalone VPA extracts payeeVpa`() {
        val result = UpiIntentDecoder.decode("support.refund@okhdfcbank")

        assertNotNull(result)
        assertEquals("support.refund@okhdfcbank", result?.payeeVpa)
        assertTrue(result?.hasIntentInversion == true)
    }

    @Test
    fun `decode non UPI message returns null`() {
        assertNull(UpiIntentDecoder.decode("Hello world, this is a plain text message"))
        assertNull(UpiIntentDecoder.decode("   "))
    }
}

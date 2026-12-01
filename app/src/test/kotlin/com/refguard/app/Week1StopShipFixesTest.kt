package com.refguard.app

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.refguard.app.api.FeedbackRequestDto
import com.refguard.app.api.FeedbackResponseDto
import com.refguard.app.api.RefGuardApiService
import com.refguard.app.api.ReportResponseDto
import com.refguard.app.api.ScanRequestDto
import com.refguard.app.api.ScanResponseDto
import com.refguard.app.domain.MismatchStatus
import com.refguard.app.domain.RiskLevel
import com.refguard.app.edge.LocalEdgeClassifier
import com.refguard.app.queue.OfflineScanQueue
import com.refguard.app.viewmodel.CommunityReportSanitizer
import com.refguard.app.viewmodel.ScanUiState
import com.refguard.app.viewmodel.ScanViewModel
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class Week1StopShipFixesTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()

    private class SpyApiService : RefGuardApiService {
        var scanCallCount = 0
        var reportCallCount = 0
        var feedbackCallCount = 0

        override suspend fun scan(request: ScanRequestDto): Response<ScanResponseDto> {
            scanCallCount++
            throw AssertionError("Privacy violation: scan() must never send user text to a remote server")
        }

        override suspend fun report(report: com.refguard.app.api.ScamReportDto): Response<ReportResponseDto> {
            reportCallCount++
            throw AssertionError("Privacy violation: report() must not call legacy server")
        }

        override suspend fun submitFeedback(feedback: FeedbackRequestDto): Response<FeedbackResponseDto> {
            feedbackCallCount++
            throw AssertionError("Privacy violation: submitFeedback() must not call legacy server")
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `embedded upi pay link inside electricity refund SMS is classified as CRITICAL intent inversion`() {
        val sms = "Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000"
        val result = LocalEdgeClassifier.classify(ScanRequest(ContentType.TEXT, sms))

        assertEquals(MismatchStatus.DETECTED, result.mismatchStatus)
        assertEquals("x@ybl", result.recipientVpa)
        assertEquals(5000.0, result.mismatchAmount ?: 0.0, 0.001)
        assertEquals(RiskLevel.CRITICAL, result.riskLevel)
    }

    @Test
    fun `genuine electricity bill UPI URI is not flagged CRITICAL or HIGH`() {
        val uri = "upi://pay?pa=bescom@icici&pn=Electricity%20Bill&am=1450"
        val result = LocalEdgeClassifier.classify(ScanRequest(ContentType.UPI_URI, uri))

        assertNotEquals(MismatchStatus.DETECTED, result.mismatchStatus)
        assertTrue(
            "Genuine electricity bill should be SAFE or WARNING, was ${result.riskLevel} (${result.riskScore})",
            result.riskLevel == RiskLevel.SAFE || result.riskLevel == RiskLevel.WARNING
        )
    }

    @Test
    fun `submitScan runs on-device without any network call or raw-text queueing`() = runTest {
        val spyApi = SpyApiService()
        val offlineQueue = OfflineScanQueue(null)
        val vm = ScanViewModel(spyApi, offlineQueue) { true }

        val req = ScanRequest(
            ContentType.TEXT,
            "Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000"
        )
        vm.submitScan(req)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("No network scan call may occur", 0, spyApi.scanCallCount)
        assertEquals("Raw message must not be queued for network upload", 0, offlineQueue.size())
        val state = vm.scanState.first()
        assertTrue(state is ScanUiState.Success)
        assertTrue((state as ScanUiState.Success).result.isLocalEdgeResult)
    }

    @Test
    fun `local edge evidence and report sanitizer do not expose raw SMS body as public indicator`() {
        val privateSms = "Hi Ravi, your account 99881122 is due for KYC update, call 9876543210"
        val result = LocalEdgeClassifier.classify(ScanRequest(ContentType.SMS_TEXT, privateSms))

        val rawExposed = result.evidenceItems.any { item ->
            item.data.contains("99881122") || item.data.contains("9876543210")
        }
        assertFalse("Evidence items must not contain unredacted personal SMS text", rawExposed)
        assertEquals("", CommunityReportSanitizer.safeIndicator(result))

        val upiResult = LocalEdgeClassifier.classify(
            ScanRequest(ContentType.TEXT, "Refund: upi://pay?pa=fraud@ybl&am=500")
        )
        assertEquals("fraud@ybl", CommunityReportSanitizer.safeIndicator(upiResult))
    }
}

package com.refguard.app

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.refguard.app.api.FeedbackRequestDto
import com.refguard.app.api.FeedbackResponseDto
import com.refguard.app.api.RefGuardApiService
import com.refguard.app.api.ReportResponseDto
import com.refguard.app.api.ScanRequestDto
import com.refguard.app.api.ScanResponseDto
import com.refguard.app.api.ScamReportDto
import com.refguard.app.domain.RiskLevel
import com.refguard.app.queue.OfflineScanQueue
import com.refguard.app.viewmodel.ReportUiState
import com.refguard.app.viewmodel.ScanUiState
import com.refguard.app.viewmodel.ScanViewModel
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.IngressError
import com.refguard.platform.models.IngressResult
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeApiService: FakeRefGuardApiService
    private lateinit var offlineQueue: OfflineScanQueue
    private lateinit var viewModel: ScanViewModel

    private var networkAvailable = true

    class FakeRefGuardApiService : RefGuardApiService {
        var scanCallCount = 0
        var reportCallCount = 0
        var feedbackCallCount = 0

        override suspend fun scan(request: ScanRequestDto): Response<ScanResponseDto> {
            scanCallCount++
            throw AssertionError("Remote scan() must never be called in on-device v1.0")
        }

        override suspend fun report(report: ScamReportDto): Response<ReportResponseDto> {
            reportCallCount++
            throw AssertionError("Remote report() must never be called in on-device v1.0")
        }

        override suspend fun submitFeedback(feedback: FeedbackRequestDto): Response<FeedbackResponseDto> {
            feedbackCallCount++
            throw AssertionError("Remote submitFeedback() must never be called in on-device v1.0")
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeApiService = FakeRefGuardApiService()
        offlineQueue = OfflineScanQueue(null)
        viewModel = ScanViewModel(fakeApiService, offlineQueue) { networkAvailable }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val validSafeRequest = ScanRequest(
        ContentType.UPI_URI,
        "upi://pay?pa=merchant@okaxis&pn=SuperStore&am=500.00&cu=INR",
        "MANUAL_INPUT",
        "2026-01-01T00:00:00Z"
    )

    private val validScamRequest = ScanRequest(
        ContentType.TEXT,
        "Congratulations! You won lottery prize Rs 5000. Claim now: upi://pay?pa=scammer@upi&am=5000",
        "MANUAL_INPUT",
        "2026-01-01T00:00:00Z"
    )

    @Test
    fun `initial state is Idle and offline queue is cleared`() = runTest {
        assertEquals(ScanUiState.Idle, viewModel.scanState.first())
        assertEquals(0, viewModel.offlineQueueSize.first())
    }

    @Test
    fun `submitScan evaluates locally without calling remote API`() = runTest {
        viewModel.submitScan(validSafeRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.scanState.first()
        assertTrue(state is ScanUiState.Success)
        assertTrue((state as ScanUiState.Success).result.isLocalEdgeResult)
        assertEquals(0, fakeApiService.scanCallCount)
        assertEquals(0, offlineQueue.size())
    }

    @Test
    fun `CRITICAL scam payload is detected on-device with zero network calls`() = runTest {
        viewModel.submitScan(validScamRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.scanState.first() as ScanUiState.Success
        assertEquals(RiskLevel.CRITICAL, state.result.riskLevel)
        assertEquals(0, fakeApiService.scanCallCount)
    }

    @Test
    fun `offline mode produces immediate local verdict without queueing raw text`() = runTest {
        networkAvailable = false
        viewModel.submitScan(validScamRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, offlineQueue.size())
        assertEquals(0, viewModel.offlineQueueSize.first())
        val state = viewModel.scanState.first()
        assertTrue(state is ScanUiState.Success)
        assertEquals(RiskLevel.CRITICAL, (state as ScanUiState.Success).result.riskLevel)
    }

    @Test
    fun `handleIngressResult with Success dispatches local scan`() = runTest {
        viewModel.handleIngressResult(IngressResult.Success(validSafeRequest))
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.scanState.first() is ScanUiState.Success)
        assertEquals(0, fakeApiService.scanCallCount)
    }

    @Test
    fun `handleIngressResult with SuccessOffline classifies immediately on-device`() = runTest {
        viewModel.handleIngressResult(IngressResult.SuccessOffline(validScamRequest))
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, offlineQueue.size())
        assertTrue(viewModel.scanState.first() is ScanUiState.Success)
    }

    @Test
    fun `handleIngressResult with EmptyContent failure shows error`() = runTest {
        viewModel.handleIngressResult(IngressResult.Failure(IngressError.EmptyContent))
        testDispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.scanState.first()
        assertTrue(state is ScanUiState.Error)
        assertTrue((state as ScanUiState.Error).isMalformed)
    }

    @Test
    fun `handleIngressResult with PermissionDenied failure shows error`() = runTest {
        viewModel.handleIngressResult(IngressResult.Failure(IngressError.PermissionDenied))
        val state = viewModel.scanState.first()
        assertTrue(state is ScanUiState.Error)
        assertTrue((state as ScanUiState.Error).message.contains("Camera"))
    }

    @Test
    fun `blank content transitions to malformed Error state`() = runTest {
        viewModel.submitScan(ScanRequest(ContentType.TEXT, "   "))
        testDispatcher.scheduler.advanceUntilIdle()
        val state = viewModel.scanState.first() as ScanUiState.Error
        assertTrue(state.isMalformed)
    }

    @Test
    fun `resetScanState returns to Idle`() = runTest {
        viewModel.submitScan(validSafeRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.scanState.first() is ScanUiState.Success)
        viewModel.resetScanState()
        assertEquals(ScanUiState.Idle, viewModel.scanState.first())
    }

    @Test
    fun `retry re-evaluates locally without network calls`() = runTest {
        viewModel.retry(validSafeRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, fakeApiService.scanCallCount)
        assertTrue(viewModel.scanState.first() is ScanUiState.Success)
    }

    @Test
    fun `submitReport and submitFeedback never invoke remote API`() = runTest {
        viewModel.submitReport("scammer@upi", "PAYMENT_SCAM", "Attempted refund trap")
        viewModel.submitFeedback("scan_1", "scammer@upi", isConfirmedFraud = false)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(0, fakeApiService.reportCallCount)
        assertEquals(0, fakeApiService.feedbackCallCount)
        assertTrue(viewModel.reportState.first() is ReportUiState.Success)
    }

    @Test
    fun `saveInvestigationManually updates historyItems and clearHistory empties it`() = runTest {
        viewModel.submitScan(validScamRequest)
        testDispatcher.scheduler.advanceUntilIdle()
        val result = (viewModel.scanState.first() as ScanUiState.Success).result

        viewModel.saveInvestigationManually(result)
        assertEquals(1, viewModel.historyItems.first().size)
        assertEquals("scammer@upi", viewModel.historyItems.first().first().recipientVpa)

        viewModel.clearHistory()
        assertTrue(viewModel.historyItems.first().isEmpty())
    }
}

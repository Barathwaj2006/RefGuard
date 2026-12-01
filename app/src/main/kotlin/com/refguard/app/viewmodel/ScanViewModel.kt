package com.refguard.app.viewmodel

import androidx.lifecycle.ViewModel
import com.refguard.app.api.RefGuardApiService
import com.refguard.app.domain.ScanResult
import com.refguard.app.edge.LocalEdgeClassifier
import com.refguard.app.history.HistoryItem
import com.refguard.app.history.InvestigationHistoryManager
import com.refguard.app.queue.OfflineScanQueue
import com.refguard.platform.models.IngressError
import com.refguard.platform.models.IngressResult
import com.refguard.platform.models.ScanRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class ScanUiState {
    object Idle : ScanUiState()
    object Scanning : ScanUiState()
    object Queued : ScanUiState()
    data class Success(val result: ScanResult) : ScanUiState()
    data class Error(val message: String, val isMalformed: Boolean = false) : ScanUiState()
}

sealed class ReportUiState {
    object Idle : ReportUiState()
    object Submitting : ReportUiState()
    data class Success(val reportId: String) : ReportUiState()
    data class Error(val message: String) : ReportUiState()
}

object CommunityReportSanitizer {
    private val VPA_REGEX = Regex("""^[a-zA-Z0-9.\-_]{2,256}@[a-zA-Z]{2,64}$""")
    private val HOST_REGEX = Regex("""https?://([a-zA-Z0-9.\-]+)""", RegexOption.IGNORE_CASE)

    /**
     * Returns only a structural indicator (VPA or host domain) safe for user-reviewed
     * reporting. Never falls back to raw SMS or message text.
     */
    fun safeIndicator(result: ScanResult): String {
        val vpa = result.recipientVpa?.trim()
        if (!vpa.isNullOrBlank() && VPA_REGEX.matches(vpa)) {
            return vpa
        }
        val uri = result.rawUri?.trim()
        if (!uri.isNullOrBlank()) {
            val host = HOST_REGEX.find(uri)?.groupValues?.getOrNull(1)
            if (!host.isNullOrBlank()) return host
        }
        return ""
    }
}

class ScanViewModel(
    @Suppress("UNUSED_PARAMETER") private val apiService: RefGuardApiService? = null,
    private val offlineQueue: OfflineScanQueue = OfflineScanQueue(null),
    private val historyManager: InvestigationHistoryManager = InvestigationHistoryManager(null),
    @Suppress("UNUSED_PARAMETER") private val isNetworkAvailable: () -> Boolean = { true }
) : ViewModel() {

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _reportState = MutableStateFlow<ReportUiState>(ReportUiState.Idle)
    val reportState: StateFlow<ReportUiState> = _reportState.asStateFlow()

    private val _offlineQueueSize = MutableStateFlow(0)
    val offlineQueueSize: StateFlow<Int> = _offlineQueueSize.asStateFlow()

    private val _historyItems = MutableStateFlow(historyManager.getHistory())
    val historyItems: StateFlow<List<HistoryItem>> = _historyItems.asStateFlow()

    init {
        // Ensure no previously persisted raw-text scan payloads remain in storage.
        offlineQueue.clear()
    }

    fun resetScanState() {
        _scanState.value = ScanUiState.Idle
    }

    fun resetReportState() {
        _reportState.value = ReportUiState.Idle
    }

    fun saveInvestigationManually(result: ScanResult) {
        historyManager.saveInvestigation(result)
        _historyItems.value = historyManager.getHistory()
    }

    fun clearHistory() {
        historyManager.clearHistory()
        _historyItems.value = emptyList()
    }

    fun retry(request: ScanRequest) {
        submitScan(request)
    }

    fun handleIngressResult(result: IngressResult) {
        when (result) {
            is IngressResult.Success -> submitScan(result.request)
            is IngressResult.SuccessOffline -> submitScan(result.request)
            is IngressResult.Failure -> {
                val err = result.error
                when (err) {
                    is IngressError.EmptyContent -> {
                        _scanState.value = ScanUiState.Error("No content provided to scan.", isMalformed = true)
                    }
                    is IngressError.PermissionDenied -> {
                        _scanState.value = ScanUiState.Error("Camera permission required for QR scanning.")
                    }
                    is IngressError.HardwareUnavailable -> {
                        _scanState.value = ScanUiState.Error("Camera hardware unavailable on device.")
                    }
                    is IngressError.InvalidPayload -> {
                        _scanState.value = ScanUiState.Error(err.message, isMalformed = true)
                    }
                    is IngressError.NoData -> {
                        _scanState.value = ScanUiState.Error(err.message)
                    }
                    is IngressError.Unknown -> {
                        _scanState.value = ScanUiState.Error(err.cause.message ?: "Unknown error")
                    }
                }
            }
        }
    }

    fun submitScan(request: ScanRequest) {
        if (request.contentValue.isBlank()) {
            _scanState.value = ScanUiState.Error("No content provided to scan.", isMalformed = true)
            return
        }
        _scanState.value = ScanUiState.Scanning
        // Always classify 100% on-device: no scan text leaves the phone or is queued for upload.
        val localResult = LocalEdgeClassifier.classify(request)
        _scanState.value = ScanUiState.Success(localResult)
    }

    fun submitReport(indicator: String, category: String, description: String) {
        // v1.0 operates without a backend; reports are prepared only via explicit user share action.
        if (indicator.isBlank() && description.isBlank()) {
            _reportState.value = ReportUiState.Error("Provide a VPA, domain, or description.")
            return
        }
        _reportState.value = ReportUiState.Success("LOCAL_DRAFT_${category.uppercase()}")
    }

    fun submitFeedback(
        scanId: String,
        recipientVpa: String? = null,
        isConfirmedFraud: Boolean = true,
        comments: String? = null
    ) {
        // v1.0 operates offline; false-alarm feedback uses explicit user-edited share flow.
    }
}

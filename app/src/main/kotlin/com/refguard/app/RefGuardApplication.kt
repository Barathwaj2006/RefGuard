package com.refguard.app

import android.app.Application
import com.refguard.app.api.FeedbackRequestDto
import com.refguard.app.api.FeedbackResponseDto
import com.refguard.app.api.RefGuardApiService
import com.refguard.app.api.ReportResponseDto
import com.refguard.app.api.ScanRequestDto
import com.refguard.app.api.ScanResponseDto
import com.refguard.app.edge.EdgeLinearModel
import com.refguard.app.edge.LocalEdgeClassifier
import com.refguard.app.history.InvestigationHistoryManager
import com.refguard.app.queue.OfflineScanQueue
import retrofit2.Response

class RefGuardApplication : Application() {

    lateinit var apiService: RefGuardApiService
        private set

    lateinit var offlineQueue: OfflineScanQueue
        private set

    lateinit var historyManager: InvestigationHistoryManager
        private set

    override fun onCreate() {
        super.onCreate()
        offlineQueue = OfflineScanQueue(this)
        offlineQueue.clear()
        historyManager = InvestigationHistoryManager(this)
        val loadedModel = EdgeLinearModel.loadFromContext(this)
        LocalEdgeClassifier.markModelLoadState(loaded = loadedModel != null)

        // v1.0 runs 100% on-device with no remote scan server.
        apiService = object : RefGuardApiService {
            override suspend fun scan(request: ScanRequestDto): Response<ScanResponseDto> {
                throw UnsupportedOperationException("On-device mode: remote scanning is disabled in v1.0")
            }

            override suspend fun report(report: com.refguard.app.api.ScamReportDto): Response<ReportResponseDto> {
                throw UnsupportedOperationException("On-device mode: remote reporting is disabled in v1.0")
            }

            override suspend fun submitFeedback(feedback: FeedbackRequestDto): Response<FeedbackResponseDto> {
                throw UnsupportedOperationException("On-device mode: remote feedback is disabled in v1.0")
            }
        }
    }
}

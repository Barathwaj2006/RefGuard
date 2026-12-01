package com.refguard.app.history

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.refguard.app.domain.RiskLevel
import com.refguard.app.domain.ScanResult

data class HistoryItem(
    val scanId: String,
    val timestamp: String,
    val title: String,
    val subtitle: String,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val recipientVpa: String?,
    val amount: Double?
)

/**
 * Privacy-safe local investigation history. Stores only structured verdict metadata
 * (never raw SMS/message contents) in private app preferences or in-memory for tests.
 */
class InvestigationHistoryManager(context: Context? = null) {

    private val prefs: SharedPreferences? = context?.getSharedPreferences(
        "refguard_history",
        Context.MODE_PRIVATE
    )
    private val memoryItems = mutableListOf<HistoryItem>()
    private val gson = Gson()
    private val storageKey = "saved_investigations_v2"

    fun saveInvestigation(result: ScanResult): HistoryItem {
        val current = getHistory().toMutableList()
        current.removeAll { it.scanId == result.scanId }

        val title = when {
            !result.recipientVpa.isNullOrBlank() -> "UPI: ${result.recipientVpa}"
            result.detectedSummary.isNotBlank() -> result.detectedSummary
            else -> "Scan (${result.riskLevel.name})"
        }

        val item = HistoryItem(
            scanId = result.scanId,
            timestamp = result.timestamp,
            title = title.take(80),
            subtitle = result.userInstruction.take(100),
            riskLevel = result.riskLevel,
            riskScore = result.riskScore,
            recipientVpa = result.recipientVpa,
            amount = result.mismatchAmount
        )

        current.add(0, item)
        val trimmed = current.take(30)
        persist(trimmed)
        return item
    }

    fun getHistory(): List<HistoryItem> {
        if (prefs == null) return memoryItems.toList()
        val json = prefs.getString(storageKey, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<HistoryItem>>() {}.type
            gson.fromJson<List<HistoryItem>>(json, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearHistory() {
        if (prefs == null) {
            memoryItems.clear()
        } else {
            prefs.edit().remove(storageKey).apply()
        }
    }

    private fun persist(items: List<HistoryItem>) {
        if (prefs == null) {
            memoryItems.clear()
            memoryItems.addAll(items)
        } else {
            prefs.edit().putString(storageKey, gson.toJson(items)).apply()
        }
    }
}

package com.refguard.app.edge

import android.content.Context
import com.google.gson.Gson
import com.refguard.platform.decoder.DecodedUpiPayload
import com.refguard.platform.decoder.UpiIntentDecoder
import com.refguard.platform.text.TextNormalizer
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class EdgeModelAsset(
    val model_version: String,
    val num_buckets: Int,
    val bias: Double,
    val platt_coef: Double,
    val platt_intercept: Double,
    val text_weights: List<Double>,
    val structured_weights: List<Double>,
    val warning_threshold: Double,
    val high_threshold: Double,
    val critical_threshold: Double
) {
    fun isValid(): Boolean =
        num_buckets > 0 &&
            text_weights.size == num_buckets &&
            structured_weights.size == 12 &&
            !bias.isNaN() &&
            !platt_coef.isNaN() &&
            !platt_intercept.isNaN()
}

/**
 * Calibrated FNV-1a hashed n-gram + structured UPI feature logistic classifier.
 * Matches ml/train.py inference mathematically for zero training-serving skew.
 */
class EdgeLinearModel(val asset: EdgeModelAsset) {

    companion object {
        private const val ASSET_FILE = "refguard_edge_v1.json"
        private const val FNV_OFFSET_BASIS = 0x811C9DC5L
        private const val FNV_PRIME = 0x01000193L
        private val TOKEN_SPLIT_REGEX = Regex("""[\s!"#$%&'()*+,\-./:;<=>?@\[\\\]^_`{|}~₹]+""")
        private val SUSPICIOUS_TLDS = listOf(".tk", ".xyz", ".top", ".work", ".click", ".gq", ".ml", ".cf", ".icu", ".rest", ".link")
        private val SHORTENERS = listOf("bit.ly/", "tinyurl.com/", "cutt.ly/", "t.co/", "rb.gy/", "is.gd/", "shorturl.at/")
        private val REMOTE_APPS = listOf("anydesk", "rustdesk", "teamviewer", "quicksupport", "ultraviewer")
        private val PIN_OTP_REGEX = Regex("""\b(upi pin|mpin|enter pin|share otp|send otp)\b""")

        @Volatile
        private var cachedInstance: EdgeLinearModel? = null

        fun loadFromContext(context: Context?): EdgeLinearModel? {
            if (context == null) return cachedInstance
            cachedInstance?.let { return it }
            return runCatching {
                context.assets.open(ASSET_FILE).use { fromStream(it) }
            }.getOrNull()?.also { cachedInstance = it }
        }

        fun fromStream(stream: InputStream): EdgeLinearModel? {
            return runCatching {
                val json = stream.bufferedReader(Charsets.UTF_8).readText()
                fromJson(json)
            }.getOrNull()
        }

        fun fromJson(json: String): EdgeLinearModel? {
            return runCatching {
                val parsed = Gson().fromJson(json, EdgeModelAsset::class.java)
                if (parsed != null && parsed.isValid()) EdgeLinearModel(parsed) else null
            }.getOrNull()
        }

        internal fun setForTest(model: EdgeLinearModel?) {
            cachedInstance = model
        }

        fun fnv1a32(data: ByteArray): Long {
            var h = FNV_OFFSET_BASIS
            for (b in data) {
                h = h xor (b.toLong() and 0xFFL)
                h = (h * FNV_PRIME) and 0xFFFFFFFFL
            }
            return h
        }

        fun sigmoid(z: Double): Double {
            return if (z >= 0.0) {
                1.0 / (1.0 + exp(-z))
            } else {
                val ez = exp(z)
                ez / (1.0 + ez)
            }
        }
    }

    fun predictProbability(rawContent: String, decodedUpi: DecodedUpiPayload? = UpiIntentDecoder.decode(rawContent)): Double {
        var logit = asset.bias

        // 1. Text FNV-1a hashed n-grams with log1p TF + L2 normalization
        val counts = HashMap<Int, Int>()
        val norm = TextNormalizer.normalize(rawContent)
        if (norm.isNotEmpty()) {
            val tokens = TOKEN_SPLIT_REGEX.split(norm).filter { it.isNotEmpty() }
            for (tok in tokens) {
                addFeature("w:$tok", counts)
            }
            for (i in 0 until tokens.size - 1) {
                addFeature("w2:${tokens[i]}_${tokens[i + 1]}", counts)
            }
            val padded = " $norm "
            val codePoints = padded.codePoints().toArray()
            val len = codePoints.size
            for (n in intArrayOf(3, 4, 5)) {
                if (len >= n) {
                    for (i in 0..(len - n)) {
                        val gram = String(codePoints, i, n)
                        addFeature("c$n:$gram", counts)
                    }
                }
            }
        }

        if (counts.isNotEmpty()) {
            val tf = HashMap<Int, Double>(counts.size)
            var sumSq = 0.0
            for ((bucket, count) in counts) {
                val v = ln(1.0 + count.toDouble())
                tf[bucket] = v
                sumSq += v * v
            }
            val denom = max(sqrt(sumSq), 1e-12)
            for ((bucket, v) in tf) {
                logit += asset.text_weights[bucket] * (v / denom)
            }
        }

        // 2. Structured protocol & domain features (exact match with ml/scripts/rule_baseline.py)
        val structured = extractStructuredFeatures(rawContent, decodedUpi)
        for (i in structured.indices) {
            logit += asset.structured_weights[i] * structured[i]
        }

        // 3. Platt scaling calibration
        val plattZ = asset.platt_coef * logit + asset.platt_intercept
        return sigmoid(plattZ)
    }

    private fun addFeature(feature: String, counts: HashMap<Int, Int>) {
        val bucket = (fnv1a32(feature.toByteArray(Charsets.UTF_8)) % asset.num_buckets).toInt()
        counts[bucket] = (counts[bucket] ?: 0) + 1
    }

    private fun extractStructuredFeatures(rawContent: String, upiPayload: DecodedUpiPayload?): DoubleArray {
        val cleaned = TextNormalizer.normalize(rawContent)
        val lower = cleaned

        val hasUpiUri = upiPayload != null && upiPayload.rawUri.startsWith("upi://", ignoreCase = true)
        val hasVpa = (upiPayload?.payeeVpa != null) || lower.contains("<vpa>")
        val amt = upiPayload?.amount
        val hasAmount = amt != null
        val amountLog = if (amt != null) min(1.0, ln(1.0 + max(0.0, amt)) / 12.0) else 0.0
        val isCollectOrDebit = (upiPayload?.isCollectOrDebit == true) ||
            (lower.contains("<vpa>") && lower.contains("upi://"))
        val hasInboundClaim = UpiIntentDecoder.hasInboundClaimText(rawContent)
        val hasIntentInversion = hasInboundClaim && isCollectOrDebit
        val hasSuspiciousTld = SUSPICIOUS_TLDS.any { lower.contains(it) }
        val hasShortener = SHORTENERS.any { lower.contains(it) }
        val hasRemoteApp = REMOTE_APPS.any { lower.contains(it) }
        val hasUrl = lower.contains("http://") || lower.contains("https://")
        val hasPinOrOtp = PIN_OTP_REGEX.containsMatchIn(lower)

        return doubleArrayOf(
            if (hasUpiUri) 1.0 else 0.0,
            if (hasVpa) 1.0 else 0.0,
            if (hasAmount) 1.0 else 0.0,
            amountLog,
            if (isCollectOrDebit) 1.0 else 0.0,
            if (hasInboundClaim) 1.0 else 0.0,
            if (hasIntentInversion) 1.0 else 0.0,
            if (hasSuspiciousTld) 1.0 else 0.0,
            if (hasShortener) 1.0 else 0.0,
            if (hasRemoteApp) 1.0 else 0.0,
            if (hasUrl) 1.0 else 0.0,
            if (hasPinOrOtp) 1.0 else 0.0
        )
    }
}

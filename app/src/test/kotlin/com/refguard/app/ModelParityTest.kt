package com.refguard.app

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.refguard.app.domain.RiskLevel
import com.refguard.app.edge.EdgeLinearModel
import com.refguard.app.edge.LocalEdgeClassifier
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class ModelParityTest {

    data class ParityVector(
        val id: String,
        val label: String,
        val language: String,
        val text: String,
        val python_prob: Double
    )

    private fun resolveFile(vararg candidates: String): File {
        return candidates.map(::File).firstOrNull { it.exists() }
            ?: throw AssertionError("Could not locate any of: ${candidates.joinToString()}")
    }

    @After
    fun tearDown() {
        EdgeLinearModel.setForTest(null)
        LocalEdgeClassifier.markModelLoadState(loaded = true)
    }

    @Test
    fun `kotlin model probabilities match python across all 50 validation parity vectors within 0_0001`() {
        val assetFile = resolveFile(
            "src/main/assets/refguard_edge_v1.json",
            "app/src/main/assets/refguard_edge_v1.json"
        )
        val parityFile = resolveFile(
            "../ml/data/parity_vectors.json",
            "ml/data/parity_vectors.json"
        )

        val model = assetFile.inputStream().use { EdgeLinearModel.fromStream(it) }
            ?: throw AssertionError("Failed to load refguard_edge_v1.json")

        val type = object : TypeToken<List<ParityVector>>() {}.type
        val vectors: List<ParityVector> = Gson().fromJson(parityFile.readText(Charsets.UTF_8), type)
        assertEquals(50, vectors.size)

        var maxDiff = 0.0
        for (vec in vectors) {
            val kotlinProb = model.predictProbability(vec.text)
            val diff = abs(kotlinProb - vec.python_prob)
            if (diff > maxDiff) maxDiff = diff
            assertTrue(
                "Parity mismatch on ${vec.id} (${vec.language}): py=${vec.python_prob}, kt=$kotlinProb, diff=$diff",
                diff <= 0.0001
            )
        }
        println("ModelParityTest max abs diff across ${vectors.size} vectors = $maxDiff")

        // Measure on-device JVM throughput & confirm zero-width evasion invariance
        val startNs = System.nanoTime()
        for (vec in vectors) {
            LocalEdgeClassifier.classify(ScanRequest(ContentType.TEXT, vec.text), model = model)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val avgMs = elapsedMs / vectors.size
        println("ModelParityTest avg JVM inference latency = $avgMs ms/message")
        assertTrue("Expected < 50 ms avg JVM inference, got $avgMs ms", avgMs < 50.0)

        val zwScam = "Congr\u200bats! You w\u200bon Rs 5000 cash\u200bback: up\u200bi://pay?pa=fraud@ybl&am=5000"
        val zwResult = LocalEdgeClassifier.classify(ScanRequest(ContentType.TEXT, zwScam), model = model)
        assertEquals(RiskLevel.CRITICAL, zwResult.riskLevel)
    }

    @Test
    fun `corrupt model JSON returns null and LocalEdgeClassifier falls back safely to rules`() {
        assertNull(EdgeLinearModel.fromJson("{not-valid-json"))
        assertNull(EdgeLinearModel.fromJson("""{"model_version":"bad","num_buckets":4}"""))

        LocalEdgeClassifier.markModelLoadState(loaded = false)
        val result = LocalEdgeClassifier.classify(
            ScanRequest(
                ContentType.TEXT,
                "Claim refund Rs 5000: upi://pay?pa=scammer@ybl&am=5000"
            ),
            model = null
        )
        assertEquals(RiskLevel.CRITICAL, result.riskLevel)
        assertTrue(result.signals.contains("model_unavailable_rule_fallback"))
        assertTrue(result.whyItMatters.contains("rule fallback"))
    }
}

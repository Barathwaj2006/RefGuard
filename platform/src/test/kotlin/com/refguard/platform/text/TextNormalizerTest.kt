package com.refguard.platform.text

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TextNormalizerTest {

    data class GoldenCase(val input: String, val expected: String)

    @Test
    fun `normalize matches shared Python golden cases identically`() {
        val candidates = listOf(
            File("../ml/data/normalizer_golden_cases.json"),
            File("ml/data/normalizer_golden_cases.json")
        )
        val goldenFile = candidates.firstOrNull { it.exists() }
        assertTrue("Expected normalizer_golden_cases.json to exist", goldenFile != null)

        val listType = object : TypeToken<List<GoldenCase>>() {}.type
        val cases: List<GoldenCase> = Gson().fromJson(goldenFile!!.readText(Charsets.UTF_8), listType)
        assertTrue(cases.size >= 5)

        cases.forEachIndexed { i, item ->
            assertEquals("Mismatch on golden case $i", item.expected, TextNormalizer.normalize(item.input))
        }
    }
}

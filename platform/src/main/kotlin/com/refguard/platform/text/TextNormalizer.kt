package com.refguard.platform.text

import java.text.Normalizer
import java.util.Locale

/**
 * Shared text normalization contract mirrored identically in ml/scripts/text_normalizer.py.
 */
object TextNormalizer {

    private val ZERO_WIDTH_REGEX = Regex("""[\u200B-\u200D\uFEFF\u00AD\u2060]""")
    private val SPACED_LETTERS_REGEX = Regex(
        """(?:^|(?<=[^a-z0-9]))([a-z](?:[\s.\-_]+[a-z]){2,})(?=$|[^a-z0-9])"""
    )
    private val SEPARATOR_REGEX = Regex("""[\s.\-_]+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val noZeroWidth = ZERO_WIDTH_REGEX.replace(nfkc, "")
        val lowered = noZeroWidth.lowercase(Locale.ROOT)
        val joined = SPACED_LETTERS_REGEX.replace(lowered) { match ->
            SEPARATOR_REGEX.replace(match.groupValues[1], "")
        }
        return WHITESPACE_REGEX.replace(joined, " ").trim()
    }
}

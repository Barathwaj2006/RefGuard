package com.refguard.platform.decoder

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class DecodedUpiPayload(
    val rawUri: String,
    val payeeVpa: String?,
    val payeeName: String?,
    val amount: Double?,
    val currency: String,
    val transactionNote: String?,
    val merchantCode: String?,
    val transactionRef: String?,
    val isCollectOrDebit: Boolean,
    val statedIntentSummary: String?,
    val hasIntentInversion: Boolean
)

object UpiIntentDecoder {

    private val ZERO_WIDTH_REGEX = Regex("""[\u200B-\u200D\uFEFF\u00AD\u2060]""")

    private val EMBEDDED_UPI_URI_REGEX = Regex(
        """upi://(?:pay|collect)(?:\?(?:<VPA>|[^\s"'<>])+)?""",
        RegexOption.IGNORE_CASE
    )

    private val STANDALONE_VPA_REGEX = Regex(
        """^[a-zA-Z0-9.\-_]{2,256}@[a-zA-Z]{2,64}$"""
    )

    // Words/phrases asserting the user will RECEIVE funds or a windfall.
    // Intentionally excludes neutral payment words like "bill" or "electricity"
    // so genuine utility payments are not mistaken for inbound reward claims.
    private val INBOUND_CLAIM_TERMS = listOf(
        "reward", "cashback", "cash back", "prize", "won", "winner",
        "lottery", "lucky draw", "refund", "bonus", "claim", "gift",
        "subsidy", "scratch card", "credited", "receive",
        "congratulations", "voucher", "overpayment"
    )

    private val INBOUND_CLAIM_PATTERNS = INBOUND_CLAIM_TERMS.map { term ->
        Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE)
    }

    private val URGENCY_TERMS = listOf(
        "urgent", "immediately", "block", "blocked", "suspended",
        "disconnect", "disconnection", "power cut", "expire", "expired",
        "penalty", "warning", "police", "legal action", "tonight"
    )

    private val URGENCY_PATTERNS = URGENCY_TERMS.map { term ->
        Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE)
    }

    private val CREDENTIAL_TERMS = listOf(
        "pin", "otp", "mpin", "password", "cvv", "card number"
    )

    private val CREDENTIAL_PATTERNS = CREDENTIAL_TERMS.map { term ->
        Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE)
    }

    fun decode(content: String): DecodedUpiPayload? {
        val trimmed = ZERO_WIDTH_REGEX.replace(content, "").trim()
        if (trimmed.isEmpty()) return null

        val extractedUri = EMBEDDED_UPI_URI_REGEX.find(trimmed)
            ?.value
            ?.trimEnd('.', ',', ';', ')', ']', '!')
        val isStandaloneVpa = extractedUri == null && STANDALONE_VPA_REGEX.matches(trimmed)

        if (extractedUri == null && !isStandaloneVpa) {
            return null
        }

        var payeeVpa: String? = null
        var payeeName: String? = null
        var amount: Double? = null
        var currency = "INR"
        var note: String? = null
        var mc: String? = null
        var tr: String? = null

        if (extractedUri != null) {
            val query = extractedUri.substringAfter("?", "")
            if (query.isNotEmpty()) {
                for (param in query.split("&")) {
                    val parts = param.split("=", limit = 2)
                    if (parts.size == 2) {
                        val key = parts[0].lowercase()
                        val value = try {
                            URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name())
                        } catch (_: Exception) {
                            parts[1]
                        }
                        when (key) {
                            "pa" -> payeeVpa = value.takeIf { it.isNotBlank() }
                            "pn" -> payeeName = value.takeIf { it.isNotBlank() }
                            "am" -> amount = value.toDoubleOrNull()
                            "cu" -> if (value.isNotBlank()) currency = value
                            "tn" -> note = value.takeIf { it.isNotBlank() }
                            "mc" -> mc = value.takeIf { it.isNotBlank() }
                            "tr" -> tr = value.takeIf { it.isNotBlank() }
                        }
                    }
                }
            }
        } else {
            payeeVpa = trimmed
        }

        val textWithoutUri = if (extractedUri != null) {
            trimmed.replace(extractedUri, " ")
        } else {
            trimmed
        }
        val textToInspect = listOfNotNull(
            textWithoutUri,
            note,
            payeeName,
            payeeVpa?.substringBefore("@")?.replace('.', ' ')?.replace('-', ' ')?.replace('_', ' ')
        ).joinToString(" ").lowercase()

        val hasInboundClaim = INBOUND_CLAIM_PATTERNS.any { it.containsMatchIn(textToInspect) }
        val isCollectOrDebit = extractedUri != null || isStandaloneVpa
        val hasIntentInversion = hasInboundClaim && isCollectOrDebit

        val statedIntent = when {
            hasInboundClaim -> "Claim prize/reward or receive incoming refund"
            URGENCY_PATTERNS.any { it.containsMatchIn(textToInspect) } -> "Urgent utility bill resolution or account unblock"
            CREDENTIAL_PATTERNS.any { it.containsMatchIn(textToInspect) } -> "Credential verification or security sync"
            else -> "Standard payment to merchant or individual contact"
        }

        return DecodedUpiPayload(
            rawUri = extractedUri ?: trimmed,
            payeeVpa = payeeVpa,
            payeeName = payeeName,
            amount = amount,
            currency = currency,
            transactionNote = note,
            merchantCode = mc,
            transactionRef = tr,
            isCollectOrDebit = isCollectOrDebit,
            statedIntentSummary = statedIntent,
            hasIntentInversion = hasIntentInversion
        )
    }

    fun hasInboundClaimText(content: String): Boolean {
        val cleaned = ZERO_WIDTH_REGEX.replace(content, "").trim()
        val decoded = decode(cleaned)
        if (decoded != null) {
            return decoded.hasIntentInversion
        }
        return INBOUND_CLAIM_PATTERNS.any { it.containsMatchIn(cleaned.lowercase()) }
    }
}

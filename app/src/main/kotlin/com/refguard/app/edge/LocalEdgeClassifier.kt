package com.refguard.app.edge

import com.refguard.app.api.EvidenceItemDto
import com.refguard.app.api.ScamChainEdgeDto
import com.refguard.app.api.ScamChainNodeDto
import com.refguard.app.domain.MismatchStatus
import com.refguard.app.domain.ProtectionAction
import com.refguard.app.domain.RiskLevel
import com.refguard.app.domain.ScanResult
import com.refguard.platform.decoder.UpiIntentDecoder
import com.refguard.platform.models.ScanRequest
import com.refguard.platform.text.TextNormalizer
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object LocalEdgeClassifier {

    @Volatile
    private var modelLoadAttemptedAndFailed: Boolean = false

    fun markModelLoadState(loaded: Boolean) {
        modelLoadAttemptedAndFailed = !loaded
    }

    private val URGENCY_TRIGGERS = mapOf(
        "electricity disconnection" to 0.90,
        "power cut" to 0.88,
        "account blocked" to 0.92,
        "account suspended" to 0.90,
        "tonight 9:30" to 0.85,
        "within 24 hours" to 0.70,
        "immediate action" to 0.75,
        "legal notice" to 0.85,
        "police complaint" to 0.88,
        "sim card block" to 0.85,
        "kyc expired" to 0.88,
        "penalty charges" to 0.75,
        "urgent verification" to 0.80,
        "court notice" to 0.90
    )

    private val DECEPTIVE_REWARDS = mapOf(
        "cashback won" to 0.85,
        "cashback reward" to 0.80,
        "lottery prize" to 0.95,
        "lucky draw winner" to 0.95,
        "scratch card" to 0.80,
        "electricity refund" to 0.90,
        "tax refund" to 0.88,
        "subsidy credited" to 0.85,
        "bonus reward" to 0.75,
        "congratulations you won" to 0.90,
        "claim your refund" to 0.85,
        "claim your prize" to 0.90,
        "festive gift" to 0.70,
        "free credit" to 0.75
    )

    private val CREDENTIAL_HARVESTING = mapOf(
        "enter pin to receive" to 0.98,
        "enter upi pin" to 0.95,
        "share otp" to 0.98,
        "send otp" to 0.95,
        "submit mpin" to 0.98,
        "scan to receive money" to 0.95,
        "approve request to accept" to 0.92,
        "verify bank details" to 0.85,
        "update pan card" to 0.80,
        "update aadhaar" to 0.80,
        "download anydesk" to 0.98,
        "download rustdesk" to 0.98,
        "download teamviewer" to 0.95
    )

    private val SUSPICIOUS_DOMAINS = listOf(".tk", ".xyz", ".top", ".work", ".click", ".gq", ".ml", ".cf", ".icu", ".rest", ".link")
    private val KNOWN_MALICIOUS_VPAS = listOf(
        "fake-cashback-reward@paytm",
        "lottery-prize-winner@upi",
        "scammer@upi",
        "electricity-support@paytm",
        "refund-claim-desk@oksbi",
        "customer-care-helpline@ybl"
    )
    private val VERIFIED_MERCHANT_WHITELIST = listOf("swiggy@", "zomato@", "amazon@", "flipkart@", "uber@", "ola@", "myntra@")

    fun classify(
        request: ScanRequest,
        model: EdgeLinearModel? = EdgeLinearModel.loadFromContext(null)
    ): ScanResult {
        val rawContent = request.contentValue
        val normalized = TextNormalizer.normalize(rawContent)
        val text = normalized.ifEmpty { rawContent.lowercase() }
        val upiPayload = UpiIntentDecoder.decode(rawContent)
        val payeeVpa: String? = upiPayload?.payeeVpa
        val amount: Double? = upiPayload?.amount
        val isDebit: Boolean = upiPayload?.isCollectOrDebit == true
        val statedIntent: String? = upiPayload?.statedIntentSummary
        val isIntentInversion = upiPayload?.hasIntentInversion == true

        val scanId = "local_" + UUID.randomUUID().toString().take(8)
        val timestamp = Instant.now().toString()

        val matchedSignals = mutableListOf<String>()
        var ruleScoreAccumulator = 0.0

        if (isIntentInversion) {
            ruleScoreAccumulator += 92.0
            matchedSignals.add("payment_intent_inversion")
            matchedSignals.add("deceptive_reward_trigger")
        }

        for ((trigger, weight) in URGENCY_TRIGGERS) {
            if (text.contains(trigger)) {
                ruleScoreAccumulator += weight * 40.0
                matchedSignals.add("urgency_coercion_${trigger.replace(' ', '_').take(20)}")
            }
        }

        for ((reward, weight) in DECEPTIVE_REWARDS) {
            if (text.contains(reward)) {
                ruleScoreAccumulator += weight * 35.0
                matchedSignals.add("reward_lure_${reward.replace(' ', '_').take(20)}")
            }
        }

        for ((harvest, weight) in CREDENTIAL_HARVESTING) {
            if (text.contains(harvest)) {
                ruleScoreAccumulator += weight * 50.0
                matchedSignals.add("credential_harvesting_${harvest.replace(' ', '_').take(20)}")
            }
        }

        val isKnownBlacklist = payeeVpa?.let { vpa -> KNOWN_MALICIOUS_VPAS.any { vpa.contains(it, ignoreCase = true) } } ?: false
        if (isKnownBlacklist) {
            ruleScoreAccumulator += 95.0
            matchedSignals.add("local_threat_blacklist_match")
        }

        val hasSuspiciousTld = SUSPICIOUS_DOMAINS.any { text.contains(it) }
        if (hasSuspiciousTld) {
            ruleScoreAccumulator += 60.0
            matchedSignals.add("suspicious_tld_domain")
        }

        val isMerchantWhitelist = payeeVpa?.let { vpa -> VERIFIED_MERCHANT_WHITELIST.any { vpa.contains(it, ignoreCase = true) } } ?: false
        if (isMerchantWhitelist && !isKnownBlacklist && !isIntentInversion) {
            ruleScoreAccumulator = 5.0
            matchedSignals.clear()
            matchedSignals.add("verified_merchant_whitelist")
        }

        val modelProb = model?.predictProbability(rawContent, upiPayload)
        val usingModel = model != null && modelProb != null

        val riskScore: Int
        val riskLevel: RiskLevel
        val confidence: Double

        if (usingModel) {
            val prob = modelProb!!
            val asset = model!!.asset
            val mlScore = (prob * 100.0).roundToInt().coerceIn(5, 99)

            // Hybrid rule: model supplies the calibrated score; rules override only for
            // confirmed inbound-credit claim + outbound UPI link or known local blacklist.
            if (isIntentInversion || isKnownBlacklist) {
                riskScore = max(mlScore, 92)
                riskLevel = RiskLevel.CRITICAL
            } else if (isMerchantWhitelist && prob < asset.high_threshold) {
                riskScore = 5
                riskLevel = RiskLevel.SAFE
            } else {
                riskScore = mlScore
                riskLevel = when {
                    prob >= asset.critical_threshold -> RiskLevel.CRITICAL
                    prob >= asset.high_threshold -> RiskLevel.HIGH
                    prob >= asset.warning_threshold -> RiskLevel.WARNING
                    else -> RiskLevel.SAFE
                }
            }
            confidence = max(prob, 1.0 - prob)
            matchedSignals.add("edge_model_${asset.model_version}_p=${String.format(Locale.US, "%.2f", prob)}")
        } else {
            riskScore = ruleScoreAccumulator.toInt().coerceIn(5, 99)
            riskLevel = when {
                riskScore >= 80 -> RiskLevel.CRITICAL
                riskScore >= 60 -> RiskLevel.HIGH
                riskScore >= 35 -> RiskLevel.WARNING
                else -> RiskLevel.SAFE
            }
            confidence = 0.80
            if (modelLoadAttemptedAndFailed) {
                matchedSignals.add("model_unavailable_rule_fallback")
            }
        }

        val protectionAction = when (riskLevel) {
            RiskLevel.CRITICAL -> ProtectionAction.DISCOURAGE_PROCEED
            RiskLevel.HIGH -> ProtectionAction.REQUIRE_CONFIRMATION
            RiskLevel.WARNING -> ProtectionAction.WARN_CAUTION
            else -> ProtectionAction.ALLOW
        }

        val summary = when (riskLevel) {
            RiskLevel.CRITICAL -> if (isIntentInversion) "Critical Payment-Intent Mismatch Detected" else "Critical Financial Fraud Vector Identified"
            RiskLevel.HIGH -> "High-Risk Phishing & Coercion Signature Detected"
            RiskLevel.WARNING -> "Unverified Payment Intent / Suspicious Metadata"
            else -> "No Fraud Indicators Detected"
        }

        val instruction = when (riskLevel) {
            RiskLevel.CRITICAL -> "DO NOT enter your UPI PIN. You NEVER need to enter a UPI PIN or scan a QR code to receive money."
            RiskLevel.HIGH -> "Do NOT share OTPs, download remote access apps, or approve payment requests from unknown senders."
            RiskLevel.WARNING -> "Verify payee identity and transaction note before proceeding."
            else -> "Standard transaction payload. Verify recipient name in your UPI application before paying."
        }

        val fallbackNote = if (!usingModel && modelLoadAttemptedAndFailed) {
            " (Notice: on-device ML model file unavailable; evaluated via protocol rule fallback.)"
        } else {
            ""
        }

        val whyItMatters = when (riskLevel) {
            RiskLevel.CRITICAL -> if (isIntentInversion) {
                "The message promises you will receive money or a reward, but the technical payload is an OUTBOUND DEBIT request. Entering your PIN will instantly deduct funds from your account.$fallbackNote"
            } else {
                "Matches known scam patterns involving credential theft, social engineering, or blacklisted fraud accounts.$fallbackNote"
            }
            RiskLevel.HIGH -> "The content creates artificial urgency, threatens service disconnection, or solicits sensitive authentication tokens.$fallbackNote"
            RiskLevel.WARNING -> "Unusual transaction parameters or unverified destination domains.$fallbackNote"
            else -> "Analyzed on-device using UPI protocol rules and edge scoring; no fraud indicators detected.$fallbackNote"
        }

        val nodes = mutableListOf<ScamChainNodeDto>()
        val edges = mutableListOf<ScamChainEdgeDto>()

        nodes.add(
            ScamChainNodeDto(
                node_id = "node_ingress",
                node_type = "INGRESS_PAYLOAD",
                state = "OBSERVED",
                confidence = 1.0,
                provenance = "REFGUARD_INGRESS_SYSTEM",
                entity_reference = request.contentType.name,
                evidence_references = listOf("ev_local_orig")
            )
        )

        if (isIntentInversion) {
            nodes.add(
                ScamChainNodeDto(
                    node_id = "node_lure",
                    node_type = "PSYCHOLOGICAL_LURE",
                    state = "INFERRED",
                    confidence = 0.96,
                    provenance = "PAYMENT_INTENT_INVERSION_ENGINE",
                    entity_reference = statedIntent ?: "Deceptive Reward / Refund Claim",
                    evidence_references = listOf("ev_local_orig")
                )
            )
            edges.add(
                ScamChainEdgeDto(
                    from_node = "node_ingress",
                    to_node = "node_lure",
                    relationship = "EXPLOITS_SOCIAL_ENGINEERING",
                    confidence = 0.95,
                    provenance = "LOCAL_EDGE_CLASSIFIER",
                    evidence_references = listOf("ev_local_orig")
                )
            )
        }

        if (payeeVpa != null) {
            nodes.add(
                ScamChainNodeDto(
                    node_id = "node_upi_dest",
                    node_type = "UPI_TARGET",
                    state = "OBSERVED",
                    confidence = 0.98,
                    provenance = "UPI_INTENT_DECODER",
                    entity_reference = payeeVpa,
                    evidence_references = listOf("ev_vpa")
                )
            )
        }

        if (isDebit) {
            val amountStr = if (amount != null) "₹$amount" else "Collect Request"
            nodes.add(
                ScamChainNodeDto(
                    node_id = "node_debit_action",
                    node_type = "DEBIT_TRAP",
                    state = if (isIntentInversion) "CRITICAL_EXECUTION" else "OUTBOUND_DEBIT",
                    confidence = 0.98,
                    provenance = "PAYMENT_INTENT_INVERSION_ENGINE",
                    entity_reference = "Outbound Debit ($amountStr)",
                    evidence_references = listOf("ev_vpa")
                )
            )
            if (payeeVpa != null) {
                edges.add(
                    ScamChainEdgeDto(
                        from_node = "node_upi_dest",
                        to_node = "node_debit_action",
                        relationship = "DIVERT_FUNDS_OUTBOUND",
                        confidence = 0.98,
                        provenance = "PAYMENT_INTENT_INVERSION_ENGINE",
                        evidence_references = listOf("ev_vpa")
                    )
                )
            }
        }

        val evidence = mutableListOf<EvidenceItemDto>()
        val signalSummary = if (matchedSignals.isEmpty()) {
            "No threat signatures matched (${rawContent.length} chars)"
        } else {
            "Matched signals: ${matchedSignals.joinToString(", ")}"
        }
        evidence.add(
            EvidenceItemDto(
                evidence_id = "ev_local_orig",
                evidence_type = "LOCAL_SIGNAL_SUMMARY",
                data = signalSummary,
                explanation = "On-device structural & lexical analysis without storing raw message text",
                source_category = "LOCAL_EDGE_CLASSIFIER"
            )
        )
        if (payeeVpa != null) {
            evidence.add(
                EvidenceItemDto(
                    evidence_id = "ev_vpa",
                    evidence_type = "UPI_VPA_IDENTIFIER",
                    data = payeeVpa,
                    explanation = "Extracted beneficiary VPA from UPI URI parameters",
                    source_category = "UPI_INTENT_DECODER"
                )
            )
        }

        return ScanResult(
            scanId = scanId,
            timestamp = timestamp,
            riskLevel = riskLevel,
            riskScore = riskScore,
            riskConfidence = confidence,
            signals = matchedSignals,
            humanExplanation = whyItMatters,
            recommendedAction = instruction,
            protectionAction = protectionAction,
            detectedSummary = summary,
            whyItMatters = whyItMatters,
            userInstruction = instruction,
            mismatchStatus = if (isIntentInversion) MismatchStatus.DETECTED else MismatchStatus.NOT_DETECTED,
            statedIntent = statedIntent,
            actualPaymentAction = if (isDebit) "OUTBOUND_DEBIT_COLLECT" else "NONE",
            paymentDirection = if (isDebit) "OUTBOUND_DEBIT" else "NONE",
            mismatchAmount = amount,
            recipientVpa = payeeVpa,
            rawUri = upiPayload?.rawUri,
            scamChainNodes = nodes,
            scamChainEdges = edges,
            evidenceItems = evidence,
            isLocalEdgeResult = true
        )
    }
}

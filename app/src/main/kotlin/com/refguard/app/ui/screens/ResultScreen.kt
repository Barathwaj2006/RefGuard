package com.refguard.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refguard.app.R
import com.refguard.app.domain.*
import com.refguard.app.ui.components.AnimatedRiskScoreRing
import com.refguard.app.ui.components.IntentInversionDiagram
import com.refguard.app.ui.components.SignalChipFlow
import com.refguard.app.ui.theme.RefGuardSemanticColors
import com.refguard.app.ui.theme.RefGuardThemeExtras
import com.refguard.app.util.UpiAppLauncher
import com.refguard.app.viewmodel.CommunityReportSanitizer
import com.refguard.app.viewmodel.ReportUiState
import com.refguard.app.viewmodel.ScanViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    result: ScanResult,
    viewModel: ScanViewModel,
    reportState: ReportUiState,
    onScanAnother: () -> Unit
) {
    val colors = RefGuardThemeExtras.colors
    val palette = riskPalette(result.riskLevel, colors)
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    var showReportDialog by remember { mutableStateOf(false) }
    var showFalseAlarmDialog by remember { mutableStateOf(false) }
    var showGuidanceDialog by remember { mutableStateOf(false) }
    var showStoppedDialog by remember { mutableStateOf(false) }
    var showWarningConfirmDialog by remember { mutableStateOf(false) }
    var upiLaunchError by remember { mutableStateOf<String?>(null) }
    var isSimpleMode by remember { mutableStateOf(false) }
    var evidenceExpanded by remember { mutableStateOf(false) }
    var feedbackRecorded by remember { mutableStateOf(false) }
    var savedToHistory by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        var initializedTts: TextToSpeech? = null
        initializedTts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                initializedTts?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        ttsInstance = initializedTts
        onDispose {
            initializedTts.stop()
            initializedTts.shutdown()
        }
    }

    val hasPaymentData = result.recipientVpa != null ||
        result.mismatchAmount != null ||
        result.mismatchStatus == MismatchStatus.DETECTED
    val canPassThroughUpi = UpiAppLauncher.isSafeUpiUri(result.rawUri)

    fun launchExternalUpiApp() {
        val chooser = UpiAppLauncher.buildExternalUpiChooser(context, result.rawUri)
        if (chooser != null) {
            upiLaunchError = null
            runCatching { context.startActivity(chooser) }
                .onFailure { upiLaunchError = "Could not open an external UPI app." }
        } else {
            upiLaunchError = "No external UPI payment app is installed on this device."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // Top comprehension utility strip: trust reassurance + Listen + Simple/Technical switch
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = colors.safeContainer,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                Text(
                    "🛡️ On-Device Verified",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.safe,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                FilledTonalButton(
                    onClick = {
                        val tts = ttsInstance
                        if (tts != null && ttsReady) {
                            if (isSpeaking) {
                                tts.stop()
                                isSpeaking = false
                            } else {
                                val speechText = buildString {
                                    append("${palette.label}. ")
                                    append("${result.detectedSummary}. ")
                                    append(result.userInstruction)
                                }
                                tts.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "refguard_verdict")
                                isSpeaking = true
                            }
                        }
                    },
                    enabled = ttsReady,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop audio readout" else "Listen to verdict",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isSpeaking) "Stop" else "Listen",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                FilledTonalButton(
                    onClick = { isSimpleMode = !isSimpleMode },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        if (isSimpleMode) Icons.Default.Visibility else Icons.Default.Lightbulb,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isSimpleMode) "Technical" else "Simple",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Hero Verdict Card: Soft semantic gradient with animated risk ring for 2-second comprehension
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.28f)),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.container,
                                colors.cardElevated
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    palette.icon,
                                    contentDescription = palette.label,
                                    tint = palette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    palette.label,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.primary,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Threat Score: ${result.riskScore}/100",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        AnimatedRiskScoreRing(
                            score = result.riskScore,
                            accentColor = palette.primary,
                            trackColor = palette.primary.copy(alpha = 0.16f),
                            size = 76.dp
                        )
                    }

                    HorizontalDivider(color = palette.primary.copy(alpha = 0.14f))

                    Text(
                        result.detectedSummary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                    Text(
                        result.userInstruction,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (result.whyItMatters.isNotBlank()) {
                        Text(
                            result.whyItMatters,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // Explicit notice when on-device ML asset is missing/corrupt so the user knows rules were used
        if (result.signals.contains("model_unavailable_rule_fallback")) {
            Surface(
                color = colors.warningContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Rule fallback notice",
                        tint = colors.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "On-device ML model unavailable — evaluated via verified UPI protocol & rule fallback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Plain-language explanation card expands cleanly right beneath the verdict when Simple is toggled
        AnimatedVisibility(
            visible = isSimpleMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = colors.brandSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.brand.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lightbulb, null, tint = colors.brand)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Plain Language Explanation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.brand
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val pinWarning = stringResource(R.string.pin_never_receives)
                    Text(
                        if (result.mismatchStatus == MismatchStatus.DETECTED) {
                            "They said you would receive ${result.statedIntent ?: "funds"}.\n\n" +
                                "But this request actually asks you to PAY ${result.mismatchAmount?.let { "₹$it" } ?: "money"}.\n\n" +
                                "👉 $pinWarning"
                        } else if (result.riskLevel == RiskLevel.CRITICAL || result.riskLevel == RiskLevel.HIGH) {
                            "This message or link matches known fraud patterns.\n\n" +
                                "👉 Do not send any money, do not share OTPs, and do not click suspicious links."
                        } else {
                            "This payment or link appears to be a normal transaction.\n\n" +
                                "👉 Make sure you recognize the merchant or recipient before proceeding."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Payment-Intent Card + Visual Inversion Comparison Diagram
        if (hasPaymentData) {
            val isMismatch = result.mismatchStatus == MismatchStatus.DETECTED
            val accent = if (isMismatch) colors.critical else palette.primary
            val cardBg = if (isMismatch) colors.criticalContainer else palette.container
            val titleText = if (isMismatch) "PAYMENT-INTENT MISMATCH" else "Payment Request Detected"

            Surface(
                color = cardBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            titleText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        if (isMismatch) {
                            Surface(
                                color = colors.critical,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            ) {
                                Text(
                                    "YOU SEND MONEY",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    result.recipientVpa?.let { vpa ->
                        Text(
                            "Recipient VPA: $vpa",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (result.mismatchAmount != null) {
                        Text(
                            "Amount: ₹${result.mismatchAmount}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            "Amount: Unavailable",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IntentInversionDiagram(
                        statedPromise = result.statedIntent ?: "Normal Payment Request",
                        actualDirectionText = if (isMismatch) {
                            "${result.actualPaymentAction} (${result.paymentDirection})"
                        } else {
                            "Standard Outbound Debit"
                        },
                        isMismatch = isMismatch,
                        accentColor = accent
                    )

                    if (isMismatch) {
                        Surface(
                            color = colors.critical,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Dangerous, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "INVERSION TRAP: They told you that you would receive money, but this request asks you to send money.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Decision Zone: immediately beneath verdict/trap so users never scroll past forensics in an emergency
        Surface(
            color = colors.cardElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.subtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Incident Response Actions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )

                if (canPassThroughUpi && result.riskLevel == RiskLevel.SAFE) {
                    Button(
                        onClick = { launchExternalUpiApp() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.safe,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.open_in_upi_app)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.open_in_upi_app),
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (canPassThroughUpi && result.riskLevel == RiskLevel.WARNING) {
                    OutlinedButton(
                        onClick = { showWarningConfirmDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, colors.warning),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = "Proceed carefully", tint = colors.warning)
                        Spacer(Modifier.width(8.dp))
                        Text("Proceed Carefully in UPI App", color = colors.warning, fontWeight = FontWeight.Bold)
                    }
                }

                if (upiLaunchError != null) {
                    Text(
                        upiLaunchError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.high
                    )
                }

                if (result.riskLevel == RiskLevel.CRITICAL || result.riskLevel == RiskLevel.HIGH) {
                    Button(
                        onClick = { showStoppedDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.critical,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.StopCircle, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.stop_transaction), fontWeight = FontWeight.Bold)
                    }

                    FilledTonalButton(
                        onClick = { showGuidanceDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Help, null)
                        Spacer(Modifier.width(8.dp))
                        Text("WHAT SHOULD I DO? (Step-by-Step)", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                            runCatching { context.startActivity(dialIntent) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.high.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.Default.Call,
                            contentDescription = stringResource(R.string.dial_1930),
                            tint = colors.high
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.dial_1930),
                            color = colors.high,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Button(
                    onClick = onScanAnother,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.brand,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.RestartAlt, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Scan Another", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Compact verdict calibration feedback bar
        Surface(
            color = colors.cardElevated,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.subtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = feedbackRecorded,
                label = "FeedbackStateTransition"
            ) { recorded ->
                if (!recorded) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Help Improve Accuracy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Was this safety verdict accurate?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.submitFeedback(result.scanId, result.recipientVpa, isConfirmedFraud = true)
                                    feedbackRecorded = true
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("🛡️ Saved Me", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { showFalseAlarmDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("⚠️ False Alarm", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = colors.safe, modifier = Modifier.size(20.dp))
                        Text(
                            "Thank you for your feedback!",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.safe,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Progressive disclosure forensic details: below primary actions for clean visual hierarchy
        SectionCard(title = "Security Intelligence Analysis", tint = colors.brand) {
            Text(
                result.humanExplanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (result.signals.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Identified Signals:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                SignalChipFlow(
                    signals = result.signals,
                    accentColor = palette.primary,
                    containerColor = palette.container
                )
            }
        }

        if (result.scamChainNodes.isNotEmpty()) {
            SectionCard(
                title = "Reconstructed Threat Stages (${result.scamChainNodes.size} steps)",
                tint = colors.high
            ) {
                result.scamChainNodes.forEachIndexed { index, node ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = colors.highContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.high
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        val nodeLabel = node.entity_reference ?: node.node_id
                        Text(
                            "${node.node_type}: $nodeLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (result.evidenceItems.isNotEmpty()) {
            Surface(
                color = colors.cardElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Evidence Pack (${result.evidenceItems.size} items)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.brand,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() }
                        )
                        IconButton(onClick = { evidenceExpanded = !evidenceExpanded }) {
                            Icon(
                                if (evidenceExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Evidence"
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = evidenceExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            result.evidenceItems.forEach { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(10.dp)) {
                                        Text(
                                            "ID: ${item.evidence_id} (${item.evidence_type})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.brand
                                        )
                                        Text(
                                            item.data,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Organized 2x2 Utility Grid replaces 4 stacked outlined rectangles to prevent button fatigue
        Surface(
            color = colors.cardElevated,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.subtleBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Save, Share & Report",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UtilityGridTile(
                        label = if (savedToHistory) "Saved to Local History" else "Save Investigation to History",
                        icon = if (savedToHistory) Icons.Default.Check else Icons.Default.BookmarkBorder,
                        enabled = !savedToHistory,
                        accent = if (savedToHistory) colors.safe else colors.brand,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.saveInvestigationManually(result)
                            savedToHistory = true
                        }
                    )
                    UtilityGridTile(
                        label = "Share Warning (Family / Groups)",
                        icon = Icons.Default.Share,
                        accent = colors.brand,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val shareText = buildString {
                                append("🛡️ RefGuard Scam Advisory\n")
                                append("Risk: ${result.riskLevel} (${result.riskScore}/100)\n")
                                append("Warning: ${result.detectedSummary}\n")
                                append("Action: ${result.userInstruction}\n\n")
                                append("Why: ${result.whyItMatters}\n")
                                append("\nChecked on-device with RefGuard.")
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Scam Warning")) }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UtilityGridTile(
                        label = "Share Evidence Summary (Cybercrime 1930)",
                        icon = Icons.Default.Description,
                        accent = colors.high,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val evidenceSummary = buildString {
                                append("🛡️ RefGuard Incident Investigation Report\n")
                                append("Incident ID: ${result.scanId}\n")
                                append("Timestamp: ${result.timestamp}\n")
                                append("Risk Severity: ${result.riskLevel} (${result.riskScore}/100)\n")
                                append("Summary: ${result.detectedSummary}\n")
                                if (result.recipientVpa != null) append("Target VPA: ${result.recipientVpa}\n")
                                if (result.mismatchAmount != null) append("Amount: ₹${result.mismatchAmount}\n")
                                if (result.signals.isNotEmpty()) append("Signals: ${result.signals.joinToString(", ")}\n")
                                append("Generated for submission to National Cybercrime Helpline 1930 / cybercrime.gov.in")
                            }
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, evidenceSummary)
                                type = "text/plain"
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Formal Evidence Summary"))
                            }
                        }
                    )
                    UtilityGridTile(
                        label = "Prepare Redacted Report",
                        icon = Icons.Default.Flag,
                        accent = colors.brand,
                        modifier = Modifier.weight(1f),
                        onClick = { showReportDialog = true }
                    )
                }
            }
        }

        Text(
            stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(16.dp))
    }

    if (showWarningConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showWarningConfirmDialog = false },
            title = { Text("Verify Before Paying") },
            text = {
                Text(
                    "RefGuard marked this request as Caution (${result.riskScore}/100). " +
                        "Only continue if you personally know and trust the payee, and verify the recipient name inside your UPI app before entering your PIN."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWarningConfirmDialog = false
                        launchExternalUpiApp()
                    }
                ) {
                    Text("Open UPI App")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarningConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStoppedDialog) {
        val pinReminder = stringResource(R.string.pin_never_receives)
        AlertDialog(
            onDismissRequest = { showStoppedDialog = false },
            title = { Text("Transaction Stopped Safely") },
            text = {
                Text(
                    "You chose not to proceed. Keep your UPI PIN private.\n\n" +
                        pinReminder,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showStoppedDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    if (showGuidanceDialog) {
        AlertDialog(
            onDismissRequest = { showGuidanceDialog = false },
            title = { Text("What Should I Do Now?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "1. ${result.recommendedAction.ifBlank { "DO NOT Enter UPI PIN" }}",
                        fontWeight = FontWeight.Bold,
                        color = colors.critical
                    )
                    Text(
                        result.userInstruction.ifBlank { "Entering your PIN authorizes outgoing payments from your bank account." },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("2. Block & Report Sender", fontWeight = FontWeight.Bold)
                    Text("Block the contact in WhatsApp, SMS, or Telegram immediately.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text("3. Call 1930 if Money Was Deducted", fontWeight = FontWeight.Bold)
                    Text("Call National Cybercrime Helpline 1930 or file on cybercrime.gov.in immediately.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showGuidanceDialog = false }) {
                    Text("Understood")
                }
            }
        )
    }

    if (showFalseAlarmDialog) {
        FalseAlarmDialog(
            scanResult = result,
            onShare = { redactedSummary ->
                viewModel.submitFeedback(result.scanId, result.recipientVpa, isConfirmedFraud = false, comments = redactedSummary)
                feedbackRecorded = true
                showFalseAlarmDialog = false
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, redactedSummary)
                    type = "text/plain"
                }
                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share False Alarm Feedback")) }
            },
            onRecordLocally = {
                viewModel.submitFeedback(result.scanId, result.recipientVpa, isConfirmedFraud = false)
                feedbackRecorded = true
                showFalseAlarmDialog = false
            },
            onDismiss = { showFalseAlarmDialog = false }
        )
    }

    if (showReportDialog) {
        ReportDialog(
            scanResult = result,
            reportState = reportState,
            onSubmit = { indicator, category, desc ->
                viewModel.submitReport(indicator, category, desc)
            },
            onDismiss = {
                showReportDialog = false
                viewModel.resetReportState()
            }
        )
    }
}

@Composable
private fun UtilityGridTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = RefGuardThemeExtras.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (enabled) colors.subtleBorder else colors.subtleBorder.copy(alpha = 0.4f)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accent else accent.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FalseAlarmDialog(
    scanResult: ScanResult,
    onShare: (String) -> Unit,
    onRecordLocally: () -> Unit,
    onDismiss: () -> Unit
) {
    val safeInd = remember(scanResult) { CommunityReportSanitizer.safeIndicator(scanResult) }
    var note by remember {
        mutableStateOf(
            buildString {
                append("RefGuard False Alarm Report\n")
                append("Verdict: ${scanResult.riskLevel} (${scanResult.riskScore}/100)\n")
                if (safeInd.isNotBlank()) append("VPA/Host: $safeInd\n")
                append("Signals: ${scanResult.signals.joinToString(", ")}\n")
                append("Example pattern (edit to remove names/phones/accounts): ")
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report False Alarm (Optional)") },
        text = {
            Column {
                Text(
                    "Remove any personal details (names, phone numbers, account numbers) before sharing. Nothing leaves your phone unless you tap Share.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(600) },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onShare(note.trim()) }) {
                Text("Share Redacted")
            }
        },
        dismissButton = {
            TextButton(onClick = onRecordLocally) {
                Text("Dismiss")
            }
        }
    )
}

@Composable
private fun SectionCard(
    title: String,
    tint: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = RefGuardThemeExtras.colors
    Surface(
        color = colors.cardElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ReportDialog(
    scanResult: ScanResult,
    reportState: ReportUiState,
    onSubmit: (indicator: String, category: String, desc: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = RefGuardThemeExtras.colors
    var indicator by remember { mutableStateOf(CommunityReportSanitizer.safeIndicator(scanResult)) }
    var description by remember { mutableStateOf("") }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prepare Redacted Scam Report") },
        text = {
            Column {
                when (reportState) {
                    is ReportUiState.Submitting -> {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is ReportUiState.Success -> {
                        Text(
                            "✓ Redacted draft ready. Nothing is sent automatically unless you share it.",
                            color = colors.safe
                        )
                    }
                    is ReportUiState.Error -> {
                        Text(
                            "Failed: ${reportState.message}",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> {
                        Text(
                            "Enter only a suspicious VPA or domain. Remove any personal names, phone numbers, OTPs, or full SMS text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = indicator,
                            onValueChange = { indicator = it.take(120) },
                            label = { Text("Suspicious VPA or Domain (optional)") },
                            placeholder = { Text("e.g. fraud-desk@ybl") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(500) },
                            label = { Text("What happened?") },
                            placeholder = { Text("e.g. Pretended to be electricity department...") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (reportState is ReportUiState.Idle || reportState is ReportUiState.Error) {
                TextButton(
                    onClick = {
                        onSubmit(indicator.trim(), "PAYMENT_SCAM", description.trim())
                        val shareDraft = buildString {
                            append("RefGuard Redacted Scam Report\n")
                            if (indicator.isNotBlank()) append("Indicator: ${indicator.trim()}\n")
                            append("Risk: ${scanResult.riskLevel} (${scanResult.riskScore}/100)\n")
                            append("Summary: ${description.trim()}")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, shareDraft)
                            type = "text/plain"
                        }
                        runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Redacted Report")) }
                    },
                    enabled = description.isNotBlank() || indicator.isNotBlank()
                ) { Text("Share") }
            } else if (reportState is ReportUiState.Success) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = {
            if (reportState !is ReportUiState.Success) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

data class RiskPalette(
    val label: String,
    val primary: Color,
    val container: Color,
    val icon: ImageVector
)

fun riskPalette(level: RiskLevel, colors: RefGuardSemanticColors): RiskPalette = when (level) {
    RiskLevel.SAFE -> RiskPalette("Safe", colors.safe, colors.safeContainer, Icons.Default.CheckCircle)
    RiskLevel.WARNING -> RiskPalette("Caution", colors.warning, colors.warningContainer, Icons.Default.Warning)
    RiskLevel.HIGH -> RiskPalette("High Risk", colors.high, colors.highContainer, Icons.Default.Error)
    RiskLevel.CRITICAL -> RiskPalette("CRITICAL — SCAM", colors.critical, colors.criticalContainer, Icons.Default.Dangerous)
    RiskLevel.UNKNOWN -> RiskPalette("Unknown", Color.Gray, Color.LightGray, Icons.AutoMirrored.Filled.HelpOutline)
}

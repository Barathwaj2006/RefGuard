package com.refguard.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.refguard.app.R
import com.refguard.app.domain.*
import com.refguard.app.ui.theme.*
import com.refguard.app.util.UpiAppLauncher
import com.refguard.app.viewmodel.CommunityReportSanitizer
import com.refguard.app.viewmodel.ReportUiState
import com.refguard.app.viewmodel.ScanViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    result: ScanResult,
    viewModel: ScanViewModel,
    reportState: ReportUiState,
    onScanAnother: () -> Unit
) {
    val palette = riskPalette(result.riskLevel)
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
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = ColorSafeContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "🛡️ On-Device Verified",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = ColorSafe,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    shape = RoundedCornerShape(12.dp)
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
                    shape = RoundedCornerShape(12.dp)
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

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    palette.label,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    "Threat Score: ${result.riskScore}/100",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.primary.copy(alpha = 0.8f)
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    palette.icon,
                    contentDescription = palette.label,
                    tint = palette.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (isSimpleMode) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lightbulb, null, tint = ColorBrand)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Plain Language Explanation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ColorBrand
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (result.mismatchStatus == MismatchStatus.DETECTED) {
                            "They said you would receive ${result.statedIntent ?: "funds"}.\n\n" +
                                "But this request actually asks you to PAY ${result.mismatchAmount?.let { "₹$it" } ?: "money"}.\n\n" +
                                "👉 DO NOT enter your UPI PIN. Entering your PIN always sends money, it never receives money."
                        } else if (result.riskLevel == RiskLevel.CRITICAL || result.riskLevel == RiskLevel.HIGH) {
                            "This message/link matches known fraud patterns.\n\n" +
                                "👉 Do not send any money, do not share OTPs, and do not click suspicious links."
                        } else {
                            "This payment/link appears to be a normal transaction.\n\n" +
                                "👉 Make sure you recognize the merchant or recipient before proceeding."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (hasPaymentData) {
            val isMismatch = result.mismatchStatus == MismatchStatus.DETECTED
            val cardColor = if (isMismatch) ColorCriticalContainer else palette.container
            val textColor = if (isMismatch) ColorCritical else palette.primary
            val titleText = if (isMismatch) "PAYMENT-INTENT MISMATCH" else "Payment Request Detected"

            Card(
                colors = CardDefaults.cardColors(containerColor = cardColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            titleText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        if (isMismatch) {
                            Surface(
                                color = ColorCritical,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "YOU SEND MONEY",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    result.recipientVpa?.let { vpa ->
                        Text("Recipient VPA: $vpa", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (result.mismatchAmount != null) {
                        Text("Amount: ₹${result.mismatchAmount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    } else {
                        Text("Amount: Unavailable", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                    }

                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))

                    result.statedIntent?.let { intent ->
                        Text("You were told: $intent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (isMismatch) {
                        val actionStr = result.actualPaymentAction
                        val dirStr = " (${result.paymentDirection})"
                        Text(
                            "Payment actually does: $actionStr$dirStr",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = ColorCritical
                        )

                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = ColorCritical,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Dangerous, null, tint = Color.White, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "INVERSION TRAP: They told you that you would receive money, but this request asks you to send money.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        Text(
                            "Standard Payment Action: Outbound Debit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // ── UPI Pass-Through for SAFE / WARNING ──────────
        if (canPassThroughUpi && (result.riskLevel == RiskLevel.SAFE || result.riskLevel == RiskLevel.WARNING)) {
            if (result.riskLevel == RiskLevel.SAFE) {
                Button(
                    onClick = { launchExternalUpiApp() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ColorSafe)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = stringResource(R.string.open_in_upi_app))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_in_upi_app))
                }
            } else {
                OutlinedButton(
                    onClick = { showWarningConfirmDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "Proceed carefully", tint = ColorWarning)
                    Spacer(Modifier.width(8.dp))
                    Text("Proceed Carefully in UPI App", color = ColorWarning)
                }
            }
            if (upiLaunchError != null) {
                Spacer(Modifier.height(6.dp))
                Text(upiLaunchError!!, style = MaterialTheme.typography.bodySmall, color = ColorHigh)
            }
            Spacer(Modifier.height(16.dp))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = palette.container),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    result.detectedSummary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    result.userInstruction,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    result.whyItMatters,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = "Security Intelligence Analysis") {
            Text(
                result.humanExplanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (result.signals.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Identified Signals:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                result.signals.forEach { signal ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text("• ", color = palette.primary, fontWeight = FontWeight.Bold)
                        Text(signal, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (result.scamChainNodes.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            SectionCard(title = "Reconstructed Threat Stages (${result.scamChainNodes.size} steps)", tint = ColorHigh) {
                result.scamChainNodes.forEachIndexed { index, node ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ColorHighContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("${index + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ColorHigh)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        val nodeLabel = node.entity_reference ?: node.node_id
                        Text(
                            "${node.node_type}: $nodeLabel",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (result.evidenceItems.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            ElevatedCard(
                shape = RoundedCornerShape(12.dp),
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
                            color = ColorBrand,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { evidenceExpanded = !evidenceExpanded }) {
                            Icon(
                                if (evidenceExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Evidence"
                            )
                        }
                    }
                    if (evidenceExpanded) {
                        Spacer(Modifier.height(8.dp))
                        result.evidenceItems.forEach { item ->
                            Column(Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    "ID: ${item.evidence_id} (${item.evidence_type})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorBrand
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

        Spacer(Modifier.height(20.dp))

        Text(
            "Incident Response Actions",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(8.dp))

        if (result.riskLevel == RiskLevel.CRITICAL || result.riskLevel == RiskLevel.HIGH) {
            Button(
                onClick = { showStoppedDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ColorCritical)
            ) {
                Icon(Icons.Default.StopCircle, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.stop_transaction))
            }

            Spacer(Modifier.height(8.dp))

            FilledTonalButton(
                onClick = { showGuidanceDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Filled.Help, null)
                Spacer(Modifier.width(8.dp))
                Text("WHAT SHOULD I DO? (Step-by-Step)")
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                    runCatching { context.startActivity(dialIntent) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Call, contentDescription = stringResource(R.string.dial_1930))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.dial_1930))
            }

            Spacer(Modifier.height(8.dp))
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (!feedbackRecorded) {
                    Text(
                        "Help Improve Accuracy",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Was this safety verdict accurate?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.submitFeedback(result.scanId, result.recipientVpa, isConfirmedFraud = true)
                                feedbackRecorded = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🛡️ Saved Me", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showFalseAlarmDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("⚠️ False Alarm", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = ColorSafe, modifier = Modifier.size(20.dp))
                        Text(
                            "Thank you for your feedback!",
                            style = MaterialTheme.typography.bodySmall,
                            color = ColorSafe,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = onScanAnother,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = ColorBrand)
        ) {
            Icon(Icons.Default.RestartAlt, null)
            Spacer(Modifier.width(8.dp))
            Text("Scan Another")
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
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
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Share, null)
            Spacer(Modifier.width(8.dp))
            Text("Share Warning (Family / Groups)")
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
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
                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Formal Evidence Summary")) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Description, null)
            Spacer(Modifier.width(8.dp))
            Text("Share Evidence Summary (Cybercrime 1930)")
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = {
                viewModel.saveInvestigationManually(result)
                savedToHistory = true
            },
            enabled = !savedToHistory,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(if (savedToHistory) Icons.Default.Check else Icons.Default.BookmarkBorder, null)
            Spacer(Modifier.width(8.dp))
            Text(if (savedToHistory) "Saved to Local History" else "Save Investigation to History")
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = { showReportDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Flag, null)
            Spacer(Modifier.width(8.dp))
            Text("Prepare Redacted Report")
        }

        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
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
        AlertDialog(
            onDismissRequest = { showStoppedDialog = false },
            title = { Text("Transaction Stopped Safely") },
            text = {
                Text(
                    "You chose not to proceed. Keep your UPI PIN private.\n\n" +
                        "Remember: You never need to enter a UPI PIN or scan a QR code to receive money.",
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
                Column {
                    Text("1. ${result.recommendedAction.ifBlank { "DO NOT Enter UPI PIN" }}", fontWeight = FontWeight.Bold, color = ColorCritical)
                    Text(result.userInstruction.ifBlank { "Entering your PIN authorizes outgoing payments from your bank account." }, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text("2. Block & Report Sender", fontWeight = FontWeight.Bold)
                    Text("Block the contact in WhatsApp, SMS, or Telegram immediately.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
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
    tint: Color = ColorBrand,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(12.dp),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportDialog(
    scanResult: ScanResult,
    reportState: ReportUiState,
    onSubmit: (indicator: String, category: String, desc: String) -> Unit,
    onDismiss: () -> Unit
) {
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
                            color = ColorSafe
                        )
                    }
                    is ReportUiState.Error -> {
                        Text("Failed: ${(reportState as ReportUiState.Error).message}", color = MaterialTheme.colorScheme.error)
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

fun riskPalette(level: RiskLevel): RiskPalette = when (level) {
    RiskLevel.SAFE -> RiskPalette("Safe", ColorSafe, ColorSafeContainer, Icons.Default.CheckCircle)
    RiskLevel.WARNING -> RiskPalette("Caution", ColorWarning, ColorWarningContainer, Icons.Default.Warning)
    RiskLevel.HIGH -> RiskPalette("High Risk", ColorHigh, ColorHighContainer, Icons.Default.Error)
    RiskLevel.CRITICAL -> RiskPalette("CRITICAL — SCAM", ColorCritical, ColorCriticalContainer, Icons.Default.Dangerous)
    RiskLevel.UNKNOWN -> RiskPalette("Unknown", Color.Gray, Color.LightGray, Icons.AutoMirrored.Filled.HelpOutline)
}

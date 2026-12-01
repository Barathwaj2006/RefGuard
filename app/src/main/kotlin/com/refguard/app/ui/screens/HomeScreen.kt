package com.refguard.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refguard.app.R
import com.refguard.app.domain.RiskLevel
import com.refguard.app.history.HistoryItem
import com.refguard.app.ui.components.AnimatedShieldCrest
import com.refguard.app.ui.theme.RefGuardThemeExtras
import com.refguard.app.viewmodel.ScanUiState
import com.refguard.app.viewmodel.ScanViewModel
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest
import java.text.DateFormat
import java.time.Instant
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: ScanViewModel,
    onNavigateToQrScan: () -> Unit
) {
    val context = LocalContext.current
    val colors = RefGuardThemeExtras.colors
    val scanState by viewModel.scanState.collectAsState()
    val reportState by viewModel.reportState.collectAsState()
    val historyItems by viewModel.historyItems.collectAsState()

    var manualInput by remember { mutableStateOf("") }
    var clipboardNotice by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val isSuccess = scanState is ScanUiState.Success

    AnimatedContent(
        targetState = isSuccess,
        transitionSpec = {
            if (targetState) {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 16 }) togetherWith
                    fadeOut(tween(180))
            } else {
                fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(180))
            }
        },
        label = "HomeToResultTransition"
    ) { showingResult ->
        val currentState = scanState
        if (showingResult && currentState is ScanUiState.Success) {
            ResultScreen(
                result = currentState.result,
                viewModel = viewModel,
                reportState = reportState,
                onScanAnother = { viewModel.resetScanState() }
            )
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = colors.brandSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Security,
                                            contentDescription = "RefGuard Shield",
                                            tint = colors.brand,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    "RefGuard",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = colors.safeContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        "On-Device",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.safe,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            // History sits in the top bar (not inline on home) so past checks stay
                            // 1 tap away without crowding the calm primary verification workspace.
                            IconButton(onClick = { showHistorySheet = true }) {
                                if (historyItems.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = colors.brand,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    if (historyItems.size > 9) "9+" else historyItems.size.toString()
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.History,
                                            contentDescription = "Recent Saved Checks"
                                        )
                                    }
                                } else {
                                    Icon(
                                        Icons.Default.History,
                                        contentDescription = "Recent Saved Checks"
                                    )
                                }
                            }
                            IconButton(onClick = { showPrivacyDialog = true }) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Privacy Policy and Disclaimer"
                                )
                            }
                        }
                    )
                }
            ) { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Upper anchor: compact trust banner establishes privacy before asking for input
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(colors.brandGradientStart, colors.brandGradientEnd)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnimatedShieldCrest(size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "On-Device UPI Intent Check",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    "Inspects UPI links & QRs offline before you enter your PIN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }

                    // Primary physical entry: prominent gradient QR action above the fold in natural reach
                    Button(
                        onClick = onNavigateToQrScan,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(colors.brandGradientStart, colors.brandGradientEnd)
                                    )
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.QrCodeScanner,
                                            contentDescription = stringResource(R.string.scan_qr),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.scan_qr),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        "Inspect merchant or payment QR before paying",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    // Text/URI workspace: Paste helper sits right beside the field it populates
                    Surface(
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "Analyze UPI URI, SMS, or Message",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .align(Alignment.CenterVertically)
                                        .semantics { heading() }
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clip = clipboard?.primaryClip
                                        val text = if (clip != null && clip.itemCount > 0) {
                                            clip.getItemAt(0).text?.toString()?.trim() ?: ""
                                        } else {
                                            ""
                                        }
                                        if (text.isNotBlank()) {
                                            clipboardNotice = null
                                            manualInput = text
                                            viewModel.submitScan(
                                                ScanRequest(
                                                    contentType = ContentType.CLIPBOARD,
                                                    contentValue = text,
                                                    sourceContext = "CLIPBOARD_INGRESS"
                                                )
                                            )
                                        } else {
                                            clipboardNotice = "Clipboard is empty. Copy a UPI link or message first."
                                        }
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.brandSurface,
                                        contentColor = colors.brand
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = stringResource(R.string.paste_clip),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        stringResource(R.string.paste_clip),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            OutlinedTextField(
                                value = manualInput,
                                onValueChange = {
                                    manualInput = it
                                    if (clipboardNotice != null) clipboardNotice = null
                                },
                                placeholder = {
                                    Text(
                                        "Paste upi://pay URI, bill reminder, or cashback message...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                trailingIcon = {
                                    AnimatedVisibility(
                                        visible = manualInput.isNotBlank(),
                                        enter = fadeIn(),
                                        exit = fadeOut()
                                    ) {
                                        IconButton(onClick = { manualInput = "" }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear input"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp)
                            )

                            AnimatedVisibility(
                                visible = clipboardNotice != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Text(
                                    clipboardNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.warning,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }

                            Spacer(Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    if (manualInput.isNotBlank()) {
                                        clipboardNotice = null
                                        viewModel.submitScan(
                                            ScanRequest(
                                                contentType = ContentType.TEXT,
                                                contentValue = manualInput.trim(),
                                                sourceContext = "MANUAL_INPUT"
                                            )
                                        )
                                    }
                                },
                                enabled = manualInput.isNotBlank() && scanState !is ScanUiState.Scanning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.brand
                                )
                            ) {
                                if (scanState is ScanUiState.Scanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = stringResource(R.string.analyze_content),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.analyze_content),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = scanState is ScanUiState.Error,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                val errorMessage = (scanState as? ScanUiState.Error)?.message.orEmpty()
                                Surface(
                                    color = colors.criticalContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Error,
                                            contentDescription = "Error",
                                            tint = colors.critical
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            errorMessage,
                                            color = colors.critical,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TrustPillChip("Offline ML")
                        TrustPillChip("No SMS Access")
                        TrustPillChip("Zero Data Sent")
                    }

                    // Anchored bottom safety net: emergency cyber helpline stays predictable without cluttering top focus
                    Surface(
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.high.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = colors.highContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Phone,
                                            contentDescription = "Helpline",
                                            tint = colors.high,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "National Cyber Fraud Helpline",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "If you suspect financial loss or entered a PIN on a fraudulent request, dial 1930 immediately or report on cybercrime.gov.in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            FilledTonalButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.highContainer,
                                    contentColor = colors.high
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.Call,
                                    contentDescription = stringResource(R.string.dial_1930),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.dial_1930), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text(
                        stringResource(R.string.disclaimer_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false }
        ) {
            HistorySheetContent(
                historyItems = historyItems,
                onClearHistory = {
                    viewModel.clearHistory()
                    showHistorySheet = false
                }
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Disclaimer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "• All text, link, and QR analysis runs locally on your phone.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• RefGuard never asks for or stores UPI PINs, OTPs, or bank passwords.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Camera and clipboard are read only when you explicitly tap Scan QR or Paste Clip.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• RefGuard reduces risk but cannot guarantee a payment is safe.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val policyIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://barathwaj2006.github.io/RefGuard/privacy.html")
                        )
                        runCatching { context.startActivity(policyIntent) }
                        showPrivacyDialog = false
                    }
                ) {
                    Text("Open Privacy Policy")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun TrustPillChip(label: String) {
    val colors = RefGuardThemeExtras.colors
    Surface(
        color = colors.brandSurface,
        shape = CircleShape
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.brand,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun HistorySheetContent(
    historyItems: List<HistoryItem>,
    onClearHistory: () -> Unit
) {
    val colors = RefGuardThemeExtras.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Recent Saved Checks",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            if (historyItems.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text("Clear")
                }
            }
        }

        if (historyItems.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No saved checks yet. After analyzing a message or QR code, tap \"Save Investigation to History\" to bookmark it locally on your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            historyItems.take(8).forEach { item ->
                val (badgeColor, badgeBg) = when (item.riskLevel) {
                    RiskLevel.CRITICAL -> colors.critical to colors.criticalContainer
                    RiskLevel.HIGH -> colors.high to colors.highContainer
                    RiskLevel.WARNING -> colors.warning to colors.warningContainer
                    else -> colors.safe to colors.safeContainer
                }
                val formattedTime = remember(item.timestamp) {
                    formatHistoryTimestamp(item.timestamp)
                }
                Surface(
                    color = colors.cardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                formattedTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            color = badgeBg,
                            shape = CircleShape
                        ) {
                            Text(
                                "${item.riskLevel.name} (${item.riskScore})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatHistoryTimestamp(raw: String): String {
    return runCatching {
        val instant = raw.toLongOrNull()?.let { Instant.ofEpochMilli(it) } ?: Instant.parse(raw)
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date.from(instant))
    }.getOrDefault(raw)
}

package com.refguard.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.refguard.app.R
import com.refguard.app.domain.RiskLevel
import com.refguard.app.ui.theme.*
import com.refguard.app.viewmodel.ScanUiState
import com.refguard.app.viewmodel.ScanViewModel
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ScanViewModel,
    onNavigateToQrScan: () -> Unit
) {
    val context = LocalContext.current
    val scanState by viewModel.scanState.collectAsState()
    val reportState by viewModel.reportState.collectAsState()
    val historyItems by viewModel.historyItems.collectAsState()

    var manualInput by remember { mutableStateOf("") }
    var clipboardNotice by remember { mutableStateOf<String?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    when (val state = scanState) {
        is ScanUiState.Success -> {
            ResultScreen(
                result = state.result,
                viewModel = viewModel,
                reportState = reportState,
                onScanAnother = { viewModel.resetScanState() }
            )
        }
        else -> {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Security,
                                    contentDescription = "RefGuard Shield",
                                    tint = ColorBrand,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("RefGuard", fontWeight = FontWeight.Bold)
                            }
                        },
                        actions = {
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
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(Modifier.height(12.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = ColorBrandSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "On-Device UPI Intent Check",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ColorBrand,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Checks UPI links, QR codes, and payment messages directly on your phone before you enter your UPI PIN. Your scanned text stays on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onNavigateToQrScan,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ColorBrand)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.scan_qr))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.scan_qr))
                        }

                        OutlinedButton(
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
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.paste_clip))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.paste_clip))
                        }
                    }

                    if (clipboardNotice != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            clipboardNotice!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = ColorWarning
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        "Analyze UPI URI, SMS, or Message",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        placeholder = { Text("Paste upi://pay URI, bill reminder, or cashback message...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(12.dp))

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
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (scanState is ScanUiState.Scanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.analyze_content))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.analyze_content))
                        }
                    }

                    if (scanState is ScanUiState.Error) {
                        Spacer(Modifier.height(16.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ColorCriticalContainer),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Error, contentDescription = "Error", tint = ColorCritical)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    (scanState as ScanUiState.Error).message,
                                    color = ColorCritical,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (historyItems.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Recent Saved Checks",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() }
                            )
                            TextButton(onClick = { viewModel.clearHistory() }) {
                                Text("Clear")
                            }
                        }
                        historyItems.take(5).forEach { item ->
                            val badgeColor = when (item.riskLevel) {
                                RiskLevel.CRITICAL -> ColorCritical
                                RiskLevel.HIGH -> ColorHigh
                                RiskLevel.WARNING -> ColorWarning
                                else -> ColorSafe
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp)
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
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            item.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "${item.riskLevel.name} (${item.riskScore})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Phone, contentDescription = "Helpline", tint = ColorHigh)
                                Spacer(Modifier.width(8.dp))
                                Text("National Cyber Fraud Helpline", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "If you suspect financial loss or entered a PIN on a fraudulent request, dial 1930 immediately or report on cybercrime.gov.in.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Dial 1930")
                                Spacer(Modifier.width(8.dp))
                                Text("Dial 1930 Helpline")
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        stringResource(R.string.disclaimer_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Disclaimer") },
            text = {
                Column {
                    Text(
                        "• All text, link, and QR analysis runs locally on your phone.\n" +
                            "• RefGuard never asks for or stores UPI PINs, OTPs, or bank passwords.\n" +
                            "• Camera and clipboard are read only when you explicitly tap Scan QR or Paste Clip.\n" +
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

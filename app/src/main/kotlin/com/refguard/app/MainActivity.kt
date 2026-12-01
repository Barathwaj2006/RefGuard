package com.refguard.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.refguard.app.ui.screens.HomeScreen
import com.refguard.app.ui.screens.QRScannerScreen
import com.refguard.app.ui.theme.RefGuardTheme
import com.refguard.app.viewmodel.ScanViewModel
import com.refguard.platform.models.ContentType
import com.refguard.platform.models.ScanRequest

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: ScanViewModel
    private var externalIntentNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as RefGuardApplication
        viewModel = ScanViewModel(
            apiService = app.apiService,
            offlineQueue = app.offlineQueue,
            historyManager = app.historyManager
        )

        handleIntent(intent)

        setContent {
            RefGuardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var currentScreen by remember { mutableStateOf("home") }

                    LaunchedEffect(externalIntentNonce) {
                        if (externalIntentNonce > 0) {
                            currentScreen = "home"
                        }
                    }

                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            if (targetState == "qr_scan") {
                                (fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                                    slideInVertically(
                                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                                        initialOffsetY = { it / 12 }
                                    )) togetherWith fadeOut(animationSpec = tween(200))
                            } else {
                                fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) togetherWith
                                    (fadeOut(animationSpec = tween(220)) +
                                        slideOutVertically(
                                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                                            targetOffsetY = { it / 12 }
                                        ))
                            }
                        },
                        label = "MainScreenTransition"
                    ) { screen ->
                        if (screen == "qr_scan") {
                            QRScannerScreen(
                                onQRScanned = { ingressResult ->
                                    viewModel.handleIngressResult(ingressResult)
                                    currentScreen = "home"
                                },
                                onBack = {
                                    currentScreen = "home"
                                }
                            )
                        } else {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateToQrScan = { currentScreen = "qr_scan" }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    if (!sharedText.isNullOrBlank()) {
                        externalIntentNonce++
                        viewModel.submitScan(
                            ScanRequest(
                                contentType = ContentType.TEXT,
                                contentValue = sharedText,
                                sourceContext = "SHARESHEET_TEXT"
                            )
                        )
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val data: Uri? = intent.data
                if (data != null) {
                    externalIntentNonce++
                    viewModel.submitScan(
                        ScanRequest(
                            contentType = ContentType.UPI_URI,
                            contentValue = data.toString(),
                            sourceContext = "INTENT_VIEW_URI"
                        )
                    )
                }
            }
        }
    }
}

package com.refguard.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.net.URI

object UpiAppLauncher {

    /**
     * Pure-JVM validation that [rawUri] is strictly a upi://pay or upi://collect URI
     * so arbitrary schemes (http, file, javascript, intent) are never launched via UPI handoff.
     */
    fun extractSafeUpiUri(rawUri: String?): String? {
        if (rawUri.isNullOrBlank()) return null
        val trimmed = rawUri.trim()
        val parsed = runCatching { URI.create(trimmed) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        val host = parsed.host?.lowercase() ?: return null
        if (scheme != "upi" || (host != "pay" && host != "collect")) return null
        return trimmed
    }

    fun isSafeUpiUri(rawUri: String?): Boolean = extractSafeUpiUri(rawUri) != null

    fun parseSafeUpiUri(rawUri: String?): Uri? {
        val safe = extractSafeUpiUri(rawUri) ?: return null
        return runCatching { Uri.parse(safe) }.getOrNull()
    }

    /**
     * Builds an explicit Intent chooser targeting external UPI apps, excluding RefGuard itself
     * to avoid re-intercepting the same payment link in a loop.
     */
    fun buildExternalUpiChooser(context: Context, rawUri: String?): Intent? {
        val upiUri = parseSafeUpiUri(rawUri) ?: return null
        val baseIntent = Intent(Intent.ACTION_VIEW, upiUri)
        val pm = context.packageManager

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(baseIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(baseIntent, 0)
        }

        val externalIntents = resolveInfos
            .mapNotNull { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info ->
                Intent(Intent.ACTION_VIEW, upiUri).apply {
                    setPackage(info.packageName)
                }
            }

        if (externalIntents.isEmpty()) return null

        val chooser = Intent.createChooser(externalIntents.first(), "Open with UPI App")
        if (externalIntents.size > 1) {
            chooser.putExtra(
                Intent.EXTRA_INITIAL_INTENTS,
                externalIntents.drop(1).toTypedArray()
            )
        }
        return chooser
    }
}

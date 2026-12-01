package com.refguard.app

import android.content.pm.PackageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManifestPrivacyContractTest {

    private fun resolveAppFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("Could not locate $relativePath in working directory ${File(".").absolutePath}")
    }

    @Test
    fun `source manifest enforces strict privacy, backup opt-out, cleartext prohibition, and UPI filters`() {
        val manifestText = resolveAppFile("src/main/AndroidManifest.xml").readText(Charsets.UTF_8)

        assertTrue("Manifest must disable backups", manifestText.contains("""android:allowBackup="false""""))
        assertTrue("Manifest must disable cleartext traffic", manifestText.contains("""android:usesCleartextTraffic="false""""))
        assertTrue(
            "Manifest must configure networkSecurityConfig",
            manifestText.contains("""android:networkSecurityConfig="@xml/network_security_config"""")
        )
        assertTrue(
            "Manifest must configure API 31+ dataExtractionRules",
            manifestText.contains("""android:dataExtractionRules="@xml/data_extraction_rules"""")
        )
        assertTrue(
            "Manifest must intercept upi://pay links",
            manifestText.contains("""android:scheme="upi" android:host="pay"""")
        )
        assertTrue(
            "Manifest must intercept upi://collect links",
            manifestText.contains("""android:scheme="upi" android:host="collect"""")
        )

        val forbiddenPermissions = listOf(
            "READ_SMS",
            "RECEIVE_SMS",
            "SEND_SMS",
            "READ_CONTACTS",
            "ACCESS_FINE_LOCATION",
            "ACCESS_COARSE_LOCATION",
            "BIND_ACCESSIBILITY_SERVICE",
            "REQUEST_INSTALL_PACKAGES",
            "SYSTEM_ALERT_WINDOW",
            "RECORD_AUDIO",
            "READ_CALL_LOG"
        )
        for (perm in forbiddenPermissions) {
            assertFalse("Manifest must never declare $perm", manifestText.contains(perm))
        }

        val netConfigText = resolveAppFile("src/main/res/xml/network_security_config.xml").readText(Charsets.UTF_8)
        assertTrue(
            "network_security_config must disallow cleartext HTTP",
            netConfigText.contains("""cleartextTrafficPermitted="false"""")
        )
    }

    @Test
    fun `merged runtime package info declares no dangerous surveillance permissions`() {
        val app = RuntimeEnvironment.getApplication()
        @Suppress("DEPRECATION")
        val pkgInfo = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        val requested = pkgInfo.requestedPermissions?.toSet() ?: emptySet()

        assertTrue(requested.contains("android.permission.CAMERA"))
        assertFalse(requested.contains("android.permission.READ_SMS"))
        assertFalse(requested.contains("android.permission.RECEIVE_SMS"))
        assertFalse(requested.contains("android.permission.READ_CONTACTS"))
        assertFalse(requested.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertFalse(requested.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        assertFalse(requested.contains("android.permission.RECORD_AUDIO"))
    }
}

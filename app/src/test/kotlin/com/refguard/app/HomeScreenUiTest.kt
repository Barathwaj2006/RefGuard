package com.refguard.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun scamJourney_displaysCriticalVerdict_1930Helper_andRedactedFalseAlarmDialog() {
        composeRule.onNodeWithText("Paste upi://pay URI, bill reminder, or cashback message...")
            .performTextInput("Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000")

        composeRule.onNodeWithText("Analyze Content").performClick()

        composeRule.onNodeWithText("CRITICAL — SCAM").assertIsDisplayed()
        composeRule.onNodeWithText("PAYMENT-INTENT MISMATCH").assertIsDisplayed()

        composeRule.onNodeWithText("Dial 1930 Cybercrime Helpline")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("⚠️ False Alarm")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Report False Alarm (Optional)").assertIsDisplayed()
        composeRule.onNodeWithText("Share Redacted").assertIsDisplayed()
    }

    @Test
    fun genuineElectricityBill_displaysSafeVerdict_andOpenInUpiButton() {
        composeRule.onNodeWithText("Paste upi://pay URI, bill reminder, or cashback message...")
            .performTextInput("upi://pay?pa=bescom@icici&pn=Electricity%20Bill&am=1450")

        composeRule.onNodeWithText("Analyze Content").performClick()

        composeRule.onNodeWithText("Safe").assertIsDisplayed()
        composeRule.onNodeWithText("Open in UPI App")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun qrScanner_withoutCameraPermission_showsRationaleFirst_andAllowsSafeReturn() {
        composeRule.onNodeWithText("Scan QR").performClick()

        composeRule.onNodeWithText("Why RefGuard Needs the Camera").assertIsDisplayed()
        composeRule.onNodeWithText("Continue & Allow Camera").assertIsDisplayed()
        composeRule.onNodeWithText("Use Paste / Text Check Instead").performClick()

        composeRule.onNodeWithText("On-Device UPI Intent Check").assertIsDisplayed()
    }

    @Test
    fun privacyDialog_opensFromTopAppBarInfoIcon() {
        composeRule.onNodeWithContentDescription("Privacy Policy and Disclaimer").performClick()
        composeRule.onNodeWithText("Privacy & Disclaimer").assertIsDisplayed()
        composeRule.onNodeWithText("Open Privacy Policy").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "hi")
    fun hindiLocale_rendersHindiPrimaryActionStrings() {
        composeRule.onNodeWithText("सामग्री जांचें").assertIsDisplayed()
        composeRule.onNodeWithText("QR स्कैन करें").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "ta")
    fun tamilLocale_rendersTamilPrimaryActionStrings() {
        composeRule.onNodeWithText("செய்தியை சோதிக்கவும்").assertIsDisplayed()
        composeRule.onNodeWithText("QR ஸ்கேன் செய்").assertIsDisplayed()
    }

    @Test
    fun saveToHistory_appearsInHistoryBottomSheet_andClearsCleanly() {
        composeRule.onNodeWithText("Paste upi://pay URI, bill reminder, or cashback message...")
            .performTextInput("Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000")

        composeRule.onNodeWithText("Analyze Content").performClick()

        composeRule.onNodeWithText("Save Investigation to History")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("Saved to Local History").assertIsDisplayed()

        composeRule.onNodeWithText("Scan Another")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithContentDescription("Recent Saved Checks").performClick()
        composeRule.onNodeWithText("Recent Saved Checks").assertIsDisplayed()
        composeRule.onNodeWithText("UPI: x@ybl").assertIsDisplayed()
        composeRule.onNodeWithText("CRITICAL (", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("Clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Recent Saved Checks").assertDoesNotExist()
    }

    @Test
    fun resultScreen_togglesSimpleModeAndTechnicalView() {
        composeRule.onNodeWithText("Paste upi://pay URI, bill reminder, or cashback message...")
            .performTextInput("Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000")

        composeRule.onNodeWithText("Analyze Content").performClick()

        composeRule.onNodeWithText("Simple").performClick()
        composeRule.onNodeWithText("Plain Language Explanation").assertIsDisplayed()

        composeRule.onNodeWithText("Technical").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Plain Language Explanation").assertDoesNotExist()
    }

    @Test
    fun resultScreen_expandsEvidencePackCard() {
        composeRule.onNodeWithText("Paste upi://pay URI, bill reminder, or cashback message...")
            .performTextInput("Claim your ₹5,000 electricity refund now: upi://pay?pa=x@ybl&am=5000")

        composeRule.onNodeWithText("Analyze Content").performClick()

        composeRule.onNodeWithContentDescription("Toggle Evidence")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithText("ev_local_orig", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }
}

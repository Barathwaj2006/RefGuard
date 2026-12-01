# RefGuard

**On-device pre-payment intent checker for Android UPI links, QR codes, and payment messages.**

[![RefGuard CI](https://github.com/Barathwaj2006/RefGuard/actions/workflows/ci.yml/badge.svg)](https://github.com/Barathwaj2006/RefGuard/actions/workflows/ci.yml)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-green.svg)]()
[![License](https://img.shields.io/badge/License-MIT-blue.svg)]()

---

## What RefGuard Does

Many UPI scams trick people into believing they are **receiving** money (lottery winnings, cashback rewards, electricity refunds), when the actual UPI link is an **outbound debit request**. Entering a UPI PIN only ever sends money—it never receives funds.

RefGuard parses `upi://pay` and `upi://collect` requests (standalone or embedded inside SMS/WhatsApp text) and evaluates them **on-device** before you open a UPI app or enter your PIN.

### Threat Scope

**What RefGuard checks:**
- Inverted-intent UPI requests (inbound reward/refund claim paired with an outbound `upi://pay` / `upi://collect` action)
- Suspicious UPI phishing links, risky TLDs, and credential/remote-access coercion patterns (OTP/PIN/AnyDesk/KYC panic)
- QR codes scanned via CameraX + Google ML Kit Barcode Scanning (on-device)

**What RefGuard does NOT cover:**
- Voice-call vishing / phone calls
- SIM-swap attacks
- Installed banking malware or APK analysis
- Post-authorization transaction reversal (if money has left your account, call **1930** or visit `cybercrime.gov.in`)

---

## Verified Capabilities in Source Code

- **100% On-Device Scan Execution:** [ScanViewModel.kt](app/src/main/kotlin/com/refguard/app/viewmodel/ScanViewModel.kt) evaluates every scan locally using [LocalEdgeClassifier.kt](app/src/main/kotlin/com/refguard/app/edge/LocalEdgeClassifier.kt) and [UpiIntentDecoder.kt](platform/src/main/kotlin/com/refguard/platform/decoder/UpiIntentDecoder.kt). Raw scan text is never sent to a remote server or queued for upload.
- **Ingress Channels ([AndroidManifest.xml](app/src/main/AndroidManifest.xml)):**
  - `ACTION_VIEW` for `upi://pay` and `upi://collect` links
  - `ACTION_SEND` (`text/plain`) from Android Sharesheet
  - CameraX + Google ML Kit QR scanner with pre-permission rationale ([QRScannerScreen.kt](app/src/main/kotlin/com/refguard/app/ui/screens/QRScannerScreen.kt))
  - Explicit tap-only clipboard paste and manual text input ([HomeScreen.kt](app/src/main/kotlin/com/refguard/app/ui/screens/HomeScreen.kt))
- **Safe User Actions, Accessibility & Release Hardening ([ResultScreen.kt](app/src/main/kotlin/com/refguard/app/ui/screens/ResultScreen.kt)):**
  - Direct **Open in UPI App** pass-through on `SAFE` verdicts (and confirmation gate on `WARNING` verdicts), excluding RefGuard itself via [UpiAppLauncher.kt](app/src/main/kotlin/com/refguard/app/util/UpiAppLauncher.kt)
  - Visual **PROMISED → ACTUAL ACTION** intent-inversion diagram, **Simple** plain-language toggle, **Text-to-Speech (`Listen`)** readout, `200%` font-scale wrapping layouts, and visible rule-engine fallback notice
  - 1-tap `tel:1930` Cybercrime Helpline dialer, shareable redacted advisories, privacy-safe local history ([InvestigationHistoryManager.kt](app/src/main/kotlin/com/refguard/app/history/InvestigationHistoryManager.kt)), SplashScreen theming, cleartext prohibition (`network_security_config.xml`), and backup exclusion (`data_extraction_rules.xml`)

---

## Release & Pilot Documentation

- **Privacy Policy & Landing Page:** [docs/index.html](docs/index.html) & [docs/privacy.html](docs/privacy.html)
- **Play Store Listing & Data Safety Answers:** [docs/play-store-listing.md](docs/play-store-listing.md)
- **Closed Beta Pilot Protocol & Report Template:** [docs/pilot-protocol.md](docs/pilot-protocol.md) & [eval/PILOT_REPORT_TEMPLATE.md](eval/PILOT_REPORT_TEMPLATE.md)

---

## Evaluation Metrics

Measured on the **811-message** leak-free sealed benchmark (`ml/data/test_sealed.jsonl`: 405 scams, 406 genuine including hard negatives, zero template overlap with training/validation; `source` != `real_consent`) and the 200-message baseline slice (`eval/baseline.md`). Re-run `python ml/train.py && python eval/evaluate.py` to reproduce.

| System | Precision | Recall | F1 | Genuine False-Alarm Rate (`HIGH`/`CRITICAL`) | Source |
| :--- | :---: | :---: | :---: | :---: | :--- |
| Rule Baseline (200-slice) | 1.000 | 0.650 | 0.788 | 0.00% | [eval/baseline.md](eval/baseline.md) |
| Rule Baseline (811 sealed) | 0.966 | 0.281 | 0.436 | 0.99% | [eval/REPORT.md](eval/REPORT.md) |
| Calibrated Edge Model (`37.7 KB`) | 1.000 | 0.943 | 0.971 | 0.00% | [eval/REPORT.md](eval/REPORT.md) |
| Hybrid (Model + Intent Rules) | 1.000 | 0.943 | 0.971 | 0.00% | [eval/REPORT.md](eval/REPORT.md) |

> **Honesty & Limitations:**
> - RefGuard currently catches **48.9%** of unseen `tanglish` `kyc_coercion` lures without URLs (detailed in [eval/REPORT.md](eval/REPORT.md)).
> - These metrics are measured on curated advisory/hard-negative splits; physical mid-range phone timing and a 30+ tester real-use pilot remain pending.
> - RefGuard reduces risk using on-device checks, but cannot guarantee any payment is 100% safe. Always verify the beneficiary name inside your UPI app before entering your PIN.

---

## Privacy

- Scanned SMS, clipboard text, and QR frames are processed locally on-device.
- RefGuard never requests `READ_SMS` or `BIND_ACCESSIBILITY_SERVICE` permissions, and never asks for UPI PINs, passwords, or OTPs.
- See [docs/privacy.html](docs/privacy.html).

---

## Building and Testing Locally

```bash
# Run unit tests across :app and :platform
./gradlew test

# Run Android Lint
./gradlew :app:lintDebug

# Assemble Debug APK / Release AAB
./gradlew :app:assembleDebug
./gradlew :app:bundleRelease
```

---

## License

MIT License.

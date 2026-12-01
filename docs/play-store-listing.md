# Google Play Store Listing & Compliance Package

> Prepared against RefGuard Production Plan v2 (Week 8): zero NPCI/bank/UPI logo or trademark misuse, strictly accurate on-device privacy claims, and transparent Data Safety / Content Rating answers.

---

## 1. Play Store Listing Text

- **App Title (30 chars max):** `RefGuard: Safe Pay Checker` *(26 chars)*
- **Short Description (80 chars max):** `Checks payment links, QR codes & messages on-device before you pay.` *(67 chars)*
- **Compatibility Framing:** `"Works with any UPI app"` *(no bank, NPCI, or wallet brand names or logos used in title, icon, feature graphic, or screenshots).*

### Full Description (Ready to Paste)

Before you enter your PIN, verify whether a payment request actually does what the message promises.

Many payment scams claim you will **receive** money (cashback rewards, electricity bill refunds, lottery winnings, KYC fixes), while embedding an **outbound pay/collect request** or coercive phishing link. Entering your payment PIN only ever sends money—it never receives funds.

**What RefGuard checks on your phone:**
- **Intent-Inversion Traps:** Compares inbound reward/refund promises against the underlying payment link action (`upi://pay` / `upi://collect`) before you open any payment app.
- **QR Code Inspection:** Scan payment QR codes locally via CameraX + bundled on-device barcode detection (only when you tap *Scan QR* after reading the camera explanation).
- **Suspicious Message & Link Signals:** Pasted SMS alerts, forwarded WhatsApp text, shorteners, suspicious domains, and credential/remote-access coercion patterns.
- **Works With Any UPI App:** Cleanly passes *Safe* links to your installed payment apps (with an explicit confirmation step on *Caution* results) while blocking unsafe pass-through by default.
- **Accessible Safety Tools:** Read-aloud *Listen* voice readout, *Simple* plain-language explanations, English/Hindi/Tamil safety phrases, 1-tap dialing to **1930** (National Cybercrime Helpline in India), and editable/redacted local reporting.

**Privacy First:**
- Scanning runs **100% on-device**. RefGuard does not upload scanned SMS text, clipboard text, or QR contents to any remote server.
- Never requests SMS reading (`READ_SMS`), Contacts, Location, or Accessibility Service permissions.
- Never asks for, reads, or stores UPI PINs, MPINs, bank passwords, or OTPs.
- App backups and unencrypted HTTP traffic are disabled (`allowBackup="false"`, `cleartextTrafficPermitted="false"`).

**Important Disclaimer:** RefGuard uses automated on-device checks to reduce risk, but cannot guarantee any transaction is 100% safe. Always verify the beneficiary name inside your payment app before authorizing any payment.

---

## 2. Store Visuals & Demo Checklist

- **App Icon:** Adaptive icon (`ic_launcher_foreground.xml` / `#1E88E5` background) — clean geometric shield mark; zero NPCI/UPI/bank logos.
- **Feature Graphic (1024 × 500 px):** Split calm sapphire-to-blue canvas showing `"Check Before You Enter Your PIN"` + `"100% On-Device • Works with any UPI app"`.
- **Six Recommended Screenshots (capture from Android 14/15 emulator or test device):**
  1. **Home Screen (Light Mode):** Trust Hero Banner + above-the-fold *Scan QR* + Input card (`Offline ML`, `No SMS Access`, `Zero Data Sent`).
  2. **CRITICAL Intent-Inversion Verdict:** `AnimatedRiskScoreRing`, **PROMISED → ACTUAL ACTION** `IntentInversionDiagram`, `DO NOT PROCEED` button, and `Dial 1930` button.
  3. **Simple Mode + Audio Listen:** Expanded *Plain Language Explanation* showing PIN safety warning in clear terms.
  4. **Safe Bill Pass-Through:** Genuine bill link showing `Safe` ring + green `Open in UPI App` button.
  5. **On-Device QR Scanner:** Animated corner-bracket viewfinder (`CameraPermissionRationale` -> scanner preview over dummy QR).
  6. **Hindi / Dark Mode View:** Localized warnings and glare-free Dark Mode palette + History sheet.
- **30-Second Demo Video Flow:** Paste electricity-refund scam -> show `CRITICAL — SCAM` mismatch -> tap *Listen* / *Simple* -> paste genuine electricity bill -> show `Safe` -> *Open in UPI App*.

---

## 3. Data Safety & Content Rating Guide

> Check merged APK/AAB manifest (`app/build/outputs/logs/manifest-merger-release-report.txt`) before submitting:

1. **Permissions in Source Manifest:** Only `CAMERA` (user-initiated QR scan) and `VIBRATE`. Prohibited surveillance permissions (`READ_SMS`, `RECEIVE_SMS`, `READ_CONTACTS`, `BIND_ACCESSIBILITY_SERVICE`, `ACCESS_FINE_LOCATION`) are blocked by CI (`ManifestPrivacyContractTest`).
2. **Transitive Manifest Note:** `com.google.mlkit:barcode-scanning:17.3.0` transitively merges `INTERNET` and `ACCESS_NETWORK_STATE` via Google DataTransport (`transport-backend-cct`). Declare honestly in Play Data Safety if DataTransport library diagnostics apply (`App info and performance / Diagnostics`, encrypted in transit, optional/non-user-identifying SDK initialization). **Zero** personal messages, contacts, financial info, photos, or scanned URIs are collected or shared by RefGuard.
3. **Crash & ANR Monitoring:** Uses **Google Play Android Vitals** (built into Play Services/Android OS) — no third-party crash SDK bundled.
4. **Target Audience & Content Rating:** General utility / Tools (Ages 13+ / Everyone depending on regional IARC questionnaire; no ads, no in-app purchases, no user-generated public feed, no unmoderated WebView).
5. **Privacy Policy URL:** `https://barathwaj2006.github.io/RefGuard/privacy.html` (source at `docs/privacy.html`).

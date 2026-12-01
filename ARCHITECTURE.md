# RefGuard System Architecture

## Overview
RefGuard is an on-device pre-execution analyzer for UPI payment links (`upi://pay`, `upi://collect`), QR codes, and payment-related messages. All scan analysis runs locally in Kotlin with zero remote scan calls.

```
[Ingress: QR Camera / Clipboard / Sharesheet / upi://pay & upi://collect / Manual Input]
                          |
                          v
[Protocol Decoder: platform/.../UpiIntentDecoder.kt]
  - Extracts embedded upi://pay or upi://collect URIs or standalone VPAs
  - Parses pa, pn, am, cu, tn, mc, tr parameters
  - Evaluates inbound-credit claim vs outbound debit (intent inversion)
                          |
                          v
[On-Device Classifier: app/.../LocalEdgeClassifier.kt + EdgeLinearModel.kt]
  - Loads calibrated refguard_edge_v1.json (37.7 KB FNV-1a + structured asset)
  - Evaluates intent inversion + lexical coercion/credential signals
  - Falls back to protocol rules with visible UI notice if model asset is unavailable
  - Produces RiskLevel (SAFE, WARNING, HIGH, CRITICAL) + ProtectionAction
                          |
                          v
[Result Presentation & Safe Handoff: ResultScreen.kt]
  - SAFE -> Open in external UPI app (excluding RefGuard)
  - WARNING -> Explicit confirmation dialog before UPI handoff
  - HIGH / CRITICAL -> Block warning, TTS Listen, 1930 dialer, redacted share
```

## Module & Hardening Structure
- `:platform` ([UpiIntentDecoder.kt](platform/src/main/kotlin/com/refguard/platform/decoder/UpiIntentDecoder.kt), [Models.kt](platform/src/main/kotlin/com/refguard/platform/models/Models.kt), [TextNormalizer.kt](platform/src/main/kotlin/com/refguard/platform/text/TextNormalizer.kt)): Pure protocol parsing, NFKC/zero-width normalization, and ingress models.
- `:app` ([MainActivity.kt](app/src/main/kotlin/com/refguard/app/MainActivity.kt), [ScanViewModel.kt](app/src/main/kotlin/com/refguard/app/viewmodel/ScanViewModel.kt), [LocalEdgeClassifier.kt](app/src/main/kotlin/com/refguard/app/edge/LocalEdgeClassifier.kt), [RefGuardGraphics.kt](app/src/main/kotlin/com/refguard/app/ui/components/RefGuardGraphics.kt), Compose screens):
  - SplashScreen launch theming (`Theme.SplashScreen`, DayNight themes in `values` / `values-night`)
  - Cleartext HTTP blocking (`network_security_config.xml`) and cloud/device-transfer backup opt-out (`allowBackup="false"`, `data_extraction_rules.xml`, `backup_rules.xml`)
  - CameraX + bundled ML Kit QR scanner with pre-permission rationale and animated viewfinder overlay
  - Privacy-safe local investigation history (`InvestigationHistoryManager.kt`) and 200%-font-scale accessible Material 3 UI
- Documentation & Release Compliance ([docs/](docs/)):
  - GitHub Pages site & privacy policy ([index.html](docs/index.html), [privacy.html](docs/privacy.html))
  - Google Play listing, Data Safety answers & Pilot Protocol ([play-store-listing.md](docs/play-store-listing.md), [pilot-protocol.md](docs/pilot-protocol.md), [PILOT_REPORT_TEMPLATE.md](eval/PILOT_REPORT_TEMPLATE.md))

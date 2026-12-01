# RefGuard System Architecture

## Overview
RefGuard is an on-device pre-execution analyzer for UPI payment links (`upi://pay`, `upi://collect`), QR codes, and payment-related messages. All scan analysis runs locally in Kotlin with zero remote scan calls.

```
[Ingress: QR Camera / Clipboard / Sharesheet / Manual Input]
                          |
                          v
[Protocol Decoder: platform/.../UpiIntentDecoder.kt]
  - Extracts embedded upi://pay or upi://collect URIs or standalone VPAs
  - Parses pa, pn, am, cu, tn, mc, tr parameters
  - Evaluates inbound-credit claim vs outbound debit (intent inversion)
                          |
                          v
[On-Device Classifier: app/.../LocalEdgeClassifier.kt]
  - Evaluates intent inversion + lexical coercion/credential signals
  - Produces RiskLevel (SAFE, WARNING, HIGH, CRITICAL) + ProtectionAction
  - Builds plain-language instructions & sanitized structural evidence
                          |
                          v
[Result Presentation & Safe Handoff: ResultScreen.kt]
  - SAFE -> Open in external UPI app (excluding RefGuard)
  - WARNING -> Explicit confirmation dialog before UPI handoff
  - HIGH / CRITICAL -> Block warning, TTS Listen, 1930 dialer, redacted share
```

## Module Structure
- `:platform` ([UpiIntentDecoder.kt](platform/src/main/kotlin/com/refguard/platform/decoder/UpiIntentDecoder.kt), [Models.kt](platform/src/main/kotlin/com/refguard/platform/models/Models.kt)): Pure protocol parsing and ingress models.
- `:app` ([ScanViewModel.kt](app/src/main/kotlin/com/refguard/app/viewmodel/ScanViewModel.kt), [LocalEdgeClassifier.kt](app/src/main/kotlin/com/refguard/app/edge/LocalEdgeClassifier.kt), Compose screens): On-device classification, local redacted history, CameraX + ML Kit QR scanning, and Material 3 UI.

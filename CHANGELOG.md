# Changelog

All notable changes toward the RefGuard v1.0 production release.

## [Unreleased]

### Security & Privacy
- Changed `applicationId` from `com.aistudio.refguard.upiprot` to `com.barathwaj.refguard` and bumped `targetSdk` to `35`.
- Removed hardcoded release keystore fallback passwords from `app/build.gradle.kts`; release signing now reads strictly from environment variables or git-ignored `local.properties` (`.env.example` added).
- Switched scanning in `ScanViewModel` to 100% on-device execution (`LocalEdgeClassifier`), removing remote scan calls, raw-text offline queueing, and raw-SMS pre-filling in `ReportDialog`.
- Added Gitleaks secret scanning and Dependabot configuration under `.github/`.

### Detection & ML Evaluation
- Fixed `UpiIntentDecoder` to extract embedded `upi://pay` / `upi://collect` URIs inside SMS/WhatsApp text and exclude neutral terms (`bill`, `electricity`) from inbound-credit reward triggers.
- Fixed zero-width character evasion across `UpiIntentDecoder`, `EdgeLinearModel`, and `TextNormalizer`.
- Added `ml/` pipeline (`SCHEMA.md`, `DATA_SOURCES.md`, `scrub_pii.py`, `text_normalizer.py`, `build_dataset.py`, `train.py`) and exported calibrated `37.7 KB` linear+structured model `app/src/main/assets/refguard_edge_v1.json`.
- Published reproducible baseline (`eval/baseline.md`) and sealed evaluation (`eval/REPORT.md`) with 95% bootstrap CIs, per-language/per-type breakdown, adversarial stress suite, and error analysis.

### App Flow, Testing & Docs
- Added `<queries>` + `UpiAppLauncher` for `SAFE` / confirmed `WARNING` UPI app handoff excluding RefGuard itself.
- Implemented privacy-safe `InvestigationHistoryManager`, Text-to-Speech `Listen` readout, 1-tap `tel:1930` dialer, camera pre-permission rationale, and optional user-redacted False Alarm dialog.
- Added Hindi (`values-hi`) and Tamil (`values-ta`) string resources (pending native-speaker QA), Robolectric Compose UI tests, Python-to-Kotlin `0.0001` parity tests, and static privacy policy (`docs/privacy.html`).

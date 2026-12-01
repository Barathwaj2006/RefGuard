# Changelog

All notable changes toward the RefGuard v1.0 production release.

## [Unreleased]

### Security, Manifest & Play Readiness
- Changed `applicationId` from `com.aistudio.refguard.upiprot` to `com.barathwaj.refguard` and bumped `targetSdk` to `35`.
- Removed hardcoded release keystore fallback passwords from `app/build.gradle.kts`; release signing now reads strictly from environment variables or git-ignored `local.properties` (`.env.example` added).
- Added Android `network_security_config.xml` (`cleartextTrafficPermitted="false"`), `data_extraction_rules.xml`, `backup_rules.xml`, `Theme.SplashScreen` DayNight themes, `upi://collect` deep-link handling, `ManifestPrivacyContractTest`, and ProGuard/R8 model keep rules.
- Switched scanning in `ScanViewModel` to 100% on-device execution (`LocalEdgeClassifier`), removing remote scan calls, raw-text offline queueing, and raw-SMS pre-filling in `ReportDialog`.
- Removed stale prototype `metadata.json` and tracked Python bytecode caches; added Gitleaks, Dependabot, release dependency graph check, and merged-manifest privacy audit in CI.

### Detection & ML Evaluation
- Fixed `UpiIntentDecoder` to extract embedded `upi://pay` / `upi://collect` URIs inside SMS/WhatsApp text and exclude neutral terms (`bill`, `electricity`) from inbound-credit reward triggers.
- Fixed zero-width character evasion across `UpiIntentDecoder`, `EdgeLinearModel`, and `TextNormalizer`.
- Added `ml/` pipeline (`SCHEMA.md`, `DATA_SOURCES.md`, `scrub_pii.py`, `text_normalizer.py`, `build_dataset.py`, `train.py`) and exported calibrated `37.7 KB` linear+structured model `app/src/main/assets/refguard_edge_v1.json`.
- Published reproducible baseline (`eval/baseline.md`) and sealed evaluation (`eval/REPORT.md`) with 95% bootstrap CIs, per-language/per-type breakdown, adversarial stress suite, error analysis, and `0.72 ms/message` JVM parity measurement.

### UI/UX, Accessibility, Testing & Pilot Docs
- Redesigned Compose UI with DayNight trust gradients (`RefGuardThemeExtras`), `AnimatedShieldCrest`, `AnimatedRiskScoreRing`, `IntentInversionDiagram`, `ScannerViewfinderOverlay`, `SignalChipFlow`, top-bar History bottom sheet, and crisp Crisis Decision priority hierarchy.
- Hardened `FlowRow` wrapping and `pin_never_receives` / `dial_1930` string resource wiring for `200%` text scaling (`fontScale = 2.0f`) and Hindi/Tamil localization (`values-hi`, `values-ta`), plus visible rule-engine fallback banner on missing/corrupt model files.
- Verified with Robolectric Compose UI tests across API 26, API 34 (100% and 200% font scale, `en`/`hi`/`ta`), and API 35, plus `UpiAppLauncher`, `InvestigationHistoryManager`, and failure modes.
- Published GitHub Pages site (`docs/index.html`, `docs/privacy.html`), Play Store listing & Data Safety guide (`docs/play-store-listing.md`), closed-beta pilot protocol (`docs/pilot-protocol.md`), and `eval/PILOT_REPORT_TEMPLATE.md`.

# RefGuard Security & Privacy Design

1. **On-Device Execution:** All scan requests are evaluated locally by `LocalEdgeClassifier` and `UpiIntentDecoder`. No raw message text or QR contents are sent to any backend server.
2. **Minimal Permissions:** RefGuard only requests `CAMERA` (when the user opens the QR scanner after viewing an explanation) and `VIBRATE`. It does not request `READ_SMS` or `BIND_ACCESSIBILITY_SERVICE`.
3. **Zero Credential Collection:** RefGuard never collects, stores, or inspects UPI PINs, MPINs, bank passwords, or OTPs.
4. **Sanitized Local History & Reporting:** `InvestigationHistoryManager` saves only verdict summaries (scan ID, timestamp, risk level, score, and VPA if present) in `Context.MODE_PRIVATE` preferences. Redacted report/false-alarm flows let the user review and edit text before explicitly sharing via the Android share sheet.
5. **Release Signing Hygiene:** Release keystore paths and passwords are read exclusively from environment variables or git-ignored `local.properties` (never committed in source).
6. **Incident Reporting:** If a user already authorized a payment in a UPI app, RefGuard provides 1-tap dialing to the National Cybercrime Helpline (**1930**) and `cybercrime.gov.in` guidance.

# RefGuard ML Dataset Schema

All dataset splits live in `ml/data/` as UTF-8 JSON Lines (`.jsonl`), where each line is one JSON object with the following fields:

| Field | Type | Values / Description |
| :--- | :--- | :--- |
| `id` | `string` | Unique deterministic sample identifier |
| `text` | `string` | PII-scrubbed message, UPI URI, or QR payload (`<PHONE>`, `<VPA>`, `<ACCOUNT>`, `<NAME>`, `<PAN>`) |
| `label` | `string` | `"SCAM"` or `"GENUINE"` |
| `scam_type` | `string` | Scams: `inverted_intent`, `kyc_coercion`, `task_job`, `reward_lottery`, `phishing_link`. Genuine: `genuine_transactional`, `genuine_bill`, `genuine_p2p`, `genuine_delivery`, `genuine_otp` |
| `language` | `string` | `"en"`, `"hi"`, `"hinglish"`, `"ta"`, `"tanglish"` |
| `source` | `string` | `"advisory_pattern"`, `"synthetic"`, `"real_consent"`, `"public_feed"` |
| `template_cluster_id` | `string` | Template family identifier used for leak-free grouped splitting |
| `is_hard_negative` | `boolean` | `true` for genuine messages sharing high-risk words (`account`, `due`, `KYC`, `electricity`, `bill`, `click`, `UPI`, `refund`) |

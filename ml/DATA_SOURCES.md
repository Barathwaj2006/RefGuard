# RefGuard Data Sources & Provenance

> **Strict Honesty Policy:** Every row in `ml/data/` explicitly records its `source`. Automated benchmark datasets shipped in this repository contain curated Indian advisory patterns and controlled synthetic variations (`source="advisory_pattern"` / `"synthetic"`). Before publishing final production accuracy claims on Google Play, replace or augment `ml/data/test_sealed.jsonl` with scrubbed real messages donated with explicit written volunteer consent (`source="real_consent"`).

## Sources

| Source ID | Description | License / Terms | Split Rule |
| :--- | :--- | :--- | :--- |
| `advisory_pattern` | Indian UPI/SMS fraud patterns modeled after public awareness advisories from National Cyber Crime Reporting Portal (`cybercrime.gov.in`), I4C, CERT-In, and RBI "RBI Kehta Hai" campaigns. | Public awareness guidance (paraphrased patterns, no proprietary bulk scrapes). | Disjoint template clusters across `train`, `val`, and `test_sealed`. |
| `synthetic` | Programmatic paraphrases, regional Hinglish/Tanglish variants, and adversarial obfuscations (`k y c`, zero-width spaces, URL shortener swaps). | Original repo-generated variations (`MIT`). | Training/validation only; excluded from `real_consent` sealed evaluation when real samples are present. |
| `genuine_hard_negative` | Curated Indian bank debit/credit alerts, utility bills (`BESCOM`, `MSEDCL`, `TANGEDCO`), delivery alerts, OTP notices, and merchant `upi://pay` QRs. | Original repo-authored patterns (`MIT`). | Disjoint merchant/template clusters across splits. |
| `real_consent` | Scrubbed messages voluntarily contributed from the author's own device and consenting testers (stripped via `ml/scripts/scrub_pii.py`). | Explicit written contributor consent. | Target for final Play Store Week 6 sealed evaluation. |

## Adding Real Volunteer Messages

1. Place raw consented lines into an **untracked** file under `ml/data/raw/` (git-ignored).
2. Run `python ml/scripts/scrub_pii.py --input ml/data/raw/... --output ml/data/real_scrubbed.jsonl`.
3. Manually audit `real_scrubbed.jsonl` to verify zero names, phone numbers, VPAs, or account numbers remain.
4. Re-run `python ml/scripts/build_dataset.py` and `python ml/train.py` and `python eval/evaluate.py`.

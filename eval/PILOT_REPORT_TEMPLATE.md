# RefGuard Pilot Evaluation Report (`eval/PILOT_REPORT.md`)

> **Template Status:** Populate and rename/copy to `eval/PILOT_REPORT.md` only with measured results after completing the 14-day Google Play closed beta pilot (Weeks 8–10 of RefGuard Production Plan v2). Never fabricate pilot numbers.

---

## 1. Pilot Cohort Summary

- **Test Track & Build Version:** Google Play Closed Testing (`com.barathwaj.refguard`, `versionName` = `<fill>`, `versionCode` = `<fill>`)
- **Duration:** `<YYYY-MM-DD>` to `<YYYY-MM-DD>` (`14+` days)
- **Consented Testers Completed:** `<N>` (`<en>`, `<hi>`, `<ta>`, `<less-technical users>`)
- **Total Scans Reported:** `<N>` (`QR`: `<N>`, `Paste/Text`: `<N>`, `Sharesheet/URI`: `<N>`)
- **Play Android Vitals Crash-Free Sessions:** `<XX.XX%>` (Target: `>= 99%`)

---

## 2. Day 1 Scenario Walkthrough Results (6 Scenarios × N Testers)

| Scenario | Understood Warning/Verdict (%) | Trusted Verdict (%) | Correct Next Action Taken (%) | Notes |
| :--- | :---: | :---: | :---: | :--- |
| Cashback / Refund Intent-Inversion | `<fill%>` | `<fill%>` | `<fill%>` | |
| Genuine Utility Bill | `<fill%>` | `<fill%>` | `<fill%>` | |
| KYC / Remote-Access Coercion | `<fill%>` | `<fill%>` | `<fill%>` | |
| Genuine P2P Split | `<fill%>` | `<fill%>` | `<fill%>` | |
| Inverted-Intent QR Scan | `<fill%>` | `<fill%>` | `<fill%>` | |
| Genuine Bank SMS Hard Negative | `<fill%>` | `<fill%>` | `<fill%>` | |

---

## 3. Real-Use False-Alarm & Triage Summary (Day 14)

- **Observed Real-Use Genuine False-Alarm Rate:** `<N false alarms / M genuine checks = X.XX%>`
- **Real Scams Caught / Prevented (if any):** `<N>` (Note: catching few/zero live scams in 14 days is expected; lead with false-alarm rate & user comprehension)
- **Triage Breakdown by Root Cause:**
  - `decoder_rule`: `<count>`
  - `missing_hard_negative`: `<count>`
  - `language_translation` (Hindi / Tamil phrasing): `<count>`
  - `link_pattern`: `<count>`
- **Top 3 Fixes Shipped from Pilot:**
  1. `<Fix #1 + commit/PR + regression test>`
  2. `<Fix #2 + commit/PR + regression test>`
  3. `<Fix #3 + commit/PR + regression test>`

---

## 4. Model Comparison (If `v1.1` Retrained on Consented Pilot Examples)

Evaluated on untouched `ml/data/test_sealed.jsonl` (`811` messages) with validation-locked thresholds (`warning=0.405`, `high=0.675`, `critical=0.825`):

| Version | Precision | Recall | F1 | Sealed Genuine False-Alarm Rate |
| :--- | :---: | :---: | :---: | :---: |
| `refguard_edge_v1.json` (`1.0.0`) | `1.000` | `0.943` | `0.971` | `0.00%` |
| `refguard_edge_v1_1.json` (`<if trained>`) | `<fill>` | `<fill>` | `<fill>` | `<fill>` |

---

## 5. Pilot Feedback & Quotes (Written Permission Obtained)

- **Clarity Mean Score (1–5):** `<fill>`
- **Trust Mean Score (1–5):** `<fill>`
- **NPS Recommend Score (0–10):** `<fill>`

1. *"<Tester Quote 1>"* — Tester `<alias, language>`
2. *"<Tester Quote 2>"* — Tester `<alias, language>`
3. *"<Tester Quote 3>"* — Tester `<alias, language>`
4. *"<Tester Quote 4>"* — Tester `<alias, language>`
5. *"<Tester Quote 5>"* — Tester `<alias, language>`

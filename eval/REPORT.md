# RefGuard Sealed Evaluation Report (`eval/REPORT.md`)

Evaluated once on `ml/data/test_sealed.jsonl` (**811** messages: **405** `SCAM`, **406** `GENUINE`) with thresholds locked on `val.jsonl` (`warning=0.405`, `high=0.675`, `critical=0.825`).

> **Provenance & Scope Note:** `test_sealed.jsonl` consists of unseen curated advisory patterns and repo-authored Indian genuine/hard-negative messages (`source` != `real_consent`) with zero template overlap against `train.jsonl` / `val.jsonl`. Re-run `python eval/evaluate.py` after adding `source=real_consent` volunteer messages.

## 1. System Comparison (with 95% Bootstrap CIs)

| System | Precision (95% CI) | Recall (95% CI) | F1 (95% CI) | Genuine False-Alarm Rate (95% CI) | Confusion Matrix (TP / FP / FN / TN) |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Rule Baseline** | 0.966 [0.929, 0.992] | 0.281 [0.238, 0.326] | 0.436 [0.382, 0.488] | 0.99% [0.24%, 2.03%] | 114 / 4 / 291 / 402 |
| **Calibrated Edge Model** | 1.000 [1.000, 1.000] | 0.943 [0.921, 0.965] | 0.971 [0.959, 0.982] | 0.00% [0.00%, 0.00%] | 382 / 0 / 23 / 406 |
| **Hybrid (Model + Intent Rules)** | 1.000 [1.000, 1.000] | 0.943 [0.921, 0.965] | 0.971 [0.959, 0.982] | 0.00% [0.00%, 0.00%] | 382 / 0 / 23 / 406 |

## 2. Breakdown by Language (Hybrid System)

| Language | Samples | Precision | Recall | F1 | Genuine False-Alarm Rate |
| :--- | :---: | :---: | :---: | :---: | :---: |
| `en` | 399 | 1.000 | 1.000 | 1.000 | 0.00% |
| `hi` | 103 | 1.000 | 1.000 | 1.000 | 0.00% |
| `hinglish` | 103 | 1.000 | 1.000 | 1.000 | 0.00% |
| `ta` | 103 | 1.000 | 1.000 | 1.000 | 0.00% |
| `tanglish` | 103 | 1.000 | 0.489 | 0.657 | 0.00% |

## 3. Breakdown by Category / Scam Type (Hybrid System)

| Category (`scam_type`) | True Label | Samples | Correct | Error / False-Alarm Rate |
| :--- | :---: | :---: | :---: | :---: |
| `genuine_bill` | `GENUINE` | 116 | 116 | 0.00% |
| `genuine_p2p` | `GENUINE` | 174 | 174 | 0.00% |
| `genuine_transactional` | `GENUINE` | 116 | 116 | 0.00% |
| `inverted_intent` | `SCAM` | 135 | 135 | 0.00% |
| `kyc_coercion` | `SCAM` | 135 | 112 | 17.04% |
| `phishing_link` | `SCAM` | 45 | 45 | 0.00% |
| `reward_lottery` | `SCAM` | 45 | 45 | 0.00% |
| `task_job` | `SCAM` | 45 | 45 | 0.00% |

## 4. Adversarial Stress Suite (Perturbed `test_sealed.jsonl`)

| Perturbation | Hybrid F1 | Hybrid Recall | Genuine False-Alarm Rate | F1 Delta vs Clean |
| :--- | :---: | :---: | :---: | :---: |
| `spaced_words` | 0.971 | 0.943 | 0.00% | +0.000 |
| `zero_width` | 0.971 | 0.943 | 0.00% | +0.000 |
| `typos` | 0.971 | 0.943 | 0.00% | +0.000 |
| `emoji_pad` | 0.971 | 0.943 | 0.00% | +0.000 |
| `shortener_swap` | 0.971 | 0.943 | 0.00% | +0.000 |

## 5. Error & Boundary Analysis (Top 20 Hardest / Closest Cases)

Ordered by classification error first, then highest uncertainty / smallest margin to ground truth:

| # | Status | True -> Pred | Prob | Language / Type | Cause Note |
| :---: | :--- | :---: | :---: | :--- | :--- |
| 1 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 2 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 3 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 4 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 5 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 6 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 7 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 8 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 9 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 10 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 11 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 12 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 13 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 14 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 15 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 16 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 17 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 18 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 19 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |
| 20 | ERROR | SCAM -> GENUINE | 0.0000 | `tanglish` / `kyc_coercion` | Missed unseen regional/obfuscation pattern |

## 6. Model Footprint, Latency & Sample-Size Caveats

- **Asset size:** `app/src/main/assets/refguard_edge_v1.json` = **37.7 KB** (0 native `.so` runtime overhead).
- **Python evaluation throughput:** **0.58 ms/message** on local host CPU; Kotlin JVM latency measured in `ModelParityTest` across 50 validation vectors = **0.72 ms/message** (`max abs diff = 2.22e-16`), and Robolectric compatibility passes on **API 26** and **API 35**. Physical mid-range Android phone timing remains **pending real-device profiling**.
- **Sample size honesty:** `test_sealed.jsonl` has **406** genuine messages (`>= 250`). A 2% rate on 406 genuine messages corresponds to ~8 messages, so the bootstrap CI above remains the honest measure until real-pilot volunteer samples are added.

### Re-run Command
```bash
python ml/train.py && python eval/evaluate.py
```

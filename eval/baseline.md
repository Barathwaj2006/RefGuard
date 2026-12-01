# Week 3 Baseline Evaluation (`eval/baseline.md`)

Measured on `ml/data/baseline_200.jsonl` (100 scams, 100 genuine Indian transactional/hard-negative messages; `HIGH`/`CRITICAL` treated as positive scam alarm).

> **Provenance Note:** This baseline benchmark uses curated advisory patterns and repo-authored genuine/hard-negative templates (`source` != `real_consent`).

## Overall Rule Engine Metrics

- **Samples:** 200 (100 `SCAM`, 100 `GENUINE`)
- **Precision:** 1.000
- **Recall:** 0.650
- **F1:** 0.788
- **Genuine False-Alarm Rate (FPR):** 0.000%
- **Confusion Matrix:** TP=65, FP=0, FN=35, TN=100

## Breakdown by Language

| Language | Count | Precision | Recall | F1 | False-Alarm Rate |
| :--- | :---: | :---: | :---: | :---: | :---: |
| `en` | 94 | 1.000 | 1.000 | 1.000 | 0.00% |
| `hinglish` | 34 | 1.000 | 0.471 | 0.640 | 0.00% |
| `ta` | 72 | 1.000 | 0.553 | 0.712 | 0.00% |

"""Evaluate the Week 1 rule engine on the 200-message baseline slice and save eval/baseline.md."""

from __future__ import annotations

import json
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "ml" / "scripts"))

from rule_baseline import classify_rule_baseline  # noqa: E402


def compute_metrics(pairs: list[tuple[bool, bool]]) -> dict[str, float | int]:
    tp = sum(1 for y, p in pairs if y and p)
    tn = sum(1 for y, p in pairs if not y and not p)
    fp = sum(1 for y, p in pairs if not y and p)
    fn = sum(1 for y, p in pairs if y and not p)
    prec = tp / (tp + fp) if (tp + fp) else 0.0
    rec = tp / (tp + fn) if (tp + fn) else 0.0
    f1 = (2 * prec * rec / (prec + rec)) if (prec + rec) else 0.0
    fpr = fp / (fp + tn) if (fp + tn) else 0.0
    return {"tp": tp, "tn": tn, "fp": fp, "fn": fn, "precision": prec, "recall": rec, "f1": f1, "fpr": fpr}


def main() -> None:
    rows = [
        json.loads(line)
        for line in (ROOT / "ml" / "data" / "baseline_200.jsonl").read_text(encoding="utf-8").splitlines()
        if line.strip()
    ]
    pairs: list[tuple[bool, bool]] = []
    by_lang: dict[str, list[tuple[bool, bool]]] = defaultdict(list)

    for row in rows:
        y_true = row["label"] == "SCAM"
        level, _ = classify_rule_baseline(row["text"])
        y_pred = level in ("HIGH", "CRITICAL")
        pairs.append((y_true, y_pred))
        by_lang[row["language"]].append((y_true, y_pred))

    overall = compute_metrics(pairs)
    lines = [
        "# Week 3 Baseline Evaluation (`eval/baseline.md`)",
        "",
        "Measured on `ml/data/baseline_200.jsonl` (100 scams, 100 genuine Indian transactional/hard-negative messages; `HIGH`/`CRITICAL` treated as positive scam alarm).",
        "",
        "> **Provenance Note:** This baseline benchmark uses curated advisory patterns and repo-authored genuine/hard-negative templates (`source` != `real_consent`).",
        "",
        "## Overall Rule Engine Metrics",
        "",
        f"- **Samples:** {len(rows)} (100 `SCAM`, 100 `GENUINE`)",
        f"- **Precision:** {overall['precision']:.3f}",
        f"- **Recall:** {overall['recall']:.3f}",
        f"- **F1:** {overall['f1']:.3f}",
        f"- **Genuine False-Alarm Rate (FPR):** {overall['fpr']:.3%}",
        f"- **Confusion Matrix:** TP={overall['tp']}, FP={overall['fp']}, FN={overall['fn']}, TN={overall['tn']}",
        "",
        "## Breakdown by Language",
        "",
        "| Language | Count | Precision | Recall | F1 | False-Alarm Rate |",
        "| :--- | :---: | :---: | :---: | :---: | :---: |",
    ]
    for lang in sorted(by_lang):
        m = compute_metrics(by_lang[lang])
        lines.append(
            f"| `{lang}` | {len(by_lang[lang])} | {m['precision']:.3f} | {m['recall']:.3f} | {m['f1']:.3f} | {m['fpr']:.2%} |"
        )

    out_path = ROOT / "eval" / "baseline.md"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Wrote {out_path} (F1={overall['f1']:.3f}, Recall={overall['recall']:.3f}, FPR={overall['fpr']:.2%})")


if __name__ == "__main__":
    main()

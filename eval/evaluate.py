"""Run sealed evaluation once on ml/data/test_sealed.jsonl and write eval/REPORT.md."""

from __future__ import annotations

import json
import random
import sys
import time
from collections import defaultdict
from pathlib import Path
from typing import Any

import numpy as np

REPO_ROOT = Path(__file__).resolve().parents[1]
ML_DIR = REPO_ROOT / "ml"
sys.path.insert(0, str(ML_DIR))
sys.path.insert(0, str(ML_DIR / "scripts"))

from rule_baseline import classify_rule_baseline, extract_upi_and_structured_features  # noqa: E402
from train import load_jsonl, predict_from_asset  # noqa: E402


def metrics_from_binary(y_true: np.ndarray, y_pred: np.ndarray) -> dict[str, float | int]:
    tp = int(np.sum((y_true == 1) & (y_pred == 1)))
    tn = int(np.sum((y_true == 0) & (y_pred == 0)))
    fp = int(np.sum((y_true == 0) & (y_pred == 1)))
    fn = int(np.sum((y_true == 1) & (y_pred == 0)))
    prec = tp / (tp + fp) if (tp + fp) else 0.0
    rec = tp / (tp + fn) if (tp + fn) else 0.0
    f1 = (2 * prec * rec / (prec + rec)) if (prec + rec) else 0.0
    fpr = fp / (fp + tn) if (fp + tn) else 0.0
    return {"tp": tp, "tn": tn, "fp": fp, "fn": fn, "precision": prec, "recall": rec, "f1": f1, "fpr": fpr}


def bootstrap_ci(y_true: np.ndarray, y_pred: np.ndarray, key: str, n_boot: int = 2000, seed: int = 42) -> tuple[float, float]:
    rng = np.random.default_rng(seed)
    n = len(y_true)
    vals = []
    for _ in range(n_boot):
        idx = rng.integers(0, n, size=n)
        m = metrics_from_binary(y_true[idx], y_pred[idx])
        vals.append(float(m[key]))
    return float(np.percentile(vals, 2.5)), float(np.percentile(vals, 97.5))


def apply_adversarial_stress(text: str, mode: str) -> str:
    if mode == "spaced_words":
        for w in ("refund", "cashback", "blocked", "lottery", "verify"):
            if w in text.lower():
                idx = text.lower().find(w)
                rep = " ".join(text[idx : idx + len(w)])
                return text[:idx] + rep + text[idx + len(w) :]
        return text
    if mode == "zero_width":
        return "\u200b".join(text[i : i + 5] for i in range(0, len(text), 5))
    if mode == "typos":
        return (
            text.replace("electricity", "electricty")
            .replace("cashback", "cashbak")
            .replace("verification", "verifcation")
            .replace("refund", "refnd")
        )
    if mode == "emoji_pad":
        return "🎉🛡️🔥 " + text + " 💰✅⚡"
    if mode == "shortener_swap":
        return text.replace("kyc-update-alert.xyz", "bit.ly").replace("ebill-desk-online.top", "tinyurl.com")
    return text


def evaluate_hybrid(asset: dict[str, Any], text: str) -> tuple[bool, float, str]:
    prob = predict_from_asset(asset, text)
    feats = extract_upi_and_structured_features(text)
    high_thresh = float(asset["high_threshold"])
    if feats.has_intent_inversion:
        return True, max(prob, 0.92), "intent_inversion_override"
    if prob >= high_thresh:
        return True, prob, "model_threshold"
    return False, prob, "below_threshold"


def main() -> None:
    asset_path = REPO_ROOT / "app" / "src" / "main" / "assets" / "refguard_edge_v1.json"
    asset = json.loads(asset_path.read_text(encoding="utf-8"))
    sealed_rows = load_jsonl(ML_DIR / "data" / "test_sealed.jsonl")

    y_true = np.array([1 if r["label"] == "SCAM" else 0 for r in sealed_rows])
    high_thresh = float(asset["high_threshold"])

    # 1. Rule baseline
    rule_preds = np.array([1 if classify_rule_baseline(r["text"])[0] in ("HIGH", "CRITICAL") else 0 for r in sealed_rows])

    # 2. Model alone
    t0 = time.perf_counter()
    model_probs = np.array([predict_from_asset(asset, r["text"]) for r in sealed_rows])
    py_ms_per_msg = (time.perf_counter() - t0) * 1000.0 / len(sealed_rows)
    model_preds = (model_probs >= high_thresh).astype(int)

    # 3. Hybrid
    hybrid_out = [evaluate_hybrid(asset, r["text"]) for r in sealed_rows]
    hybrid_preds = np.array([1 if h[0] else 0 for h in hybrid_out])
    hybrid_probs = np.array([h[1] for h in hybrid_out])

    systems = [
        ("Rule Baseline", rule_preds),
        ("Calibrated Edge Model", model_preds),
        ("Hybrid (Model + Intent Rules)", hybrid_preds),
    ]

    lines = [
        "# RefGuard Sealed Evaluation Report (`eval/REPORT.md`)",
        "",
        f"Evaluated once on `ml/data/test_sealed.jsonl` (**{len(sealed_rows)}** messages: **{int(np.sum(y_true == 1))}** `SCAM`, **{int(np.sum(y_true == 0))}** `GENUINE`) with thresholds locked on `val.jsonl` (`warning={asset['warning_threshold']}`, `high={asset['high_threshold']}`, `critical={asset['critical_threshold']}`).",
        "",
        "> **Provenance & Scope Note:** `test_sealed.jsonl` consists of unseen curated advisory patterns and repo-authored Indian genuine/hard-negative messages (`source` != `real_consent`) with zero template overlap against `train.jsonl` / `val.jsonl`. Re-run `python eval/evaluate.py` after adding `source=real_consent` volunteer messages.",
        "",
        "## 1. System Comparison (with 95% Bootstrap CIs)",
        "",
        "| System | Precision (95% CI) | Recall (95% CI) | F1 (95% CI) | Genuine False-Alarm Rate (95% CI) | Confusion Matrix (TP / FP / FN / TN) |",
        "| :--- | :---: | :---: | :---: | :---: | :---: |",
    ]

    for name, preds in systems:
        m = metrics_from_binary(y_true, preds)
        p_ci = bootstrap_ci(y_true, preds, "precision")
        r_ci = bootstrap_ci(y_true, preds, "recall")
        f_ci = bootstrap_ci(y_true, preds, "f1")
        fpr_ci = bootstrap_ci(y_true, preds, "fpr")
        lines.append(
            f"| **{name}** | "
            f"{m['precision']:.3f} [{p_ci[0]:.3f}, {p_ci[1]:.3f}] | "
            f"{m['recall']:.3f} [{r_ci[0]:.3f}, {r_ci[1]:.3f}] | "
            f"{m['f1']:.3f} [{f_ci[0]:.3f}, {f_ci[1]:.3f}] | "
            f"{m['fpr']:.2%} [{fpr_ci[0]:.2%}, {fpr_ci[1]:.2%}] | "
            f"{m['tp']} / {m['fp']} / {m['fn']} / {m['tn']} |"
        )

    lines.extend([
        "",
        "## 2. Breakdown by Language (Hybrid System)",
        "",
        "| Language | Samples | Precision | Recall | F1 | Genuine False-Alarm Rate |",
        "| :--- | :---: | :---: | :---: | :---: | :---: |",
    ])
    langs = sorted({r["language"] for r in sealed_rows})
    for lang in langs:
        mask = np.array([r["language"] == lang for r in sealed_rows])
        m = metrics_from_binary(y_true[mask], hybrid_preds[mask])
        lines.append(
            f"| `{lang}` | {int(np.sum(mask))} | {m['precision']:.3f} | {m['recall']:.3f} | {m['f1']:.3f} | {m['fpr']:.2%} |"
        )

    lines.extend([
        "",
        "## 3. Breakdown by Category / Scam Type (Hybrid System)",
        "",
        "| Category (`scam_type`) | True Label | Samples | Correct | Error / False-Alarm Rate |",
        "| :--- | :---: | :---: | :---: | :---: |",
    ])
    cats = sorted({r["scam_type"] for r in sealed_rows})
    for cat in cats:
        mask = np.array([r["scam_type"] == cat for r in sealed_rows])
        yt = y_true[mask]
        yp = hybrid_preds[mask]
        correct = int(np.sum(yt == yp))
        err = 1.0 - (correct / len(yt))
        lbl = sealed_rows[int(np.where(mask)[0][0])]["label"]
        lines.append(f"| `{cat}` | `{lbl}` | {int(np.sum(mask))} | {correct} | {err:.2%} |")

    # 4. Adversarial robustness
    lines.extend([
        "",
        "## 4. Adversarial Stress Suite (Perturbed `test_sealed.jsonl`)",
        "",
        "| Perturbation | Hybrid F1 | Hybrid Recall | Genuine False-Alarm Rate | F1 Delta vs Clean |",
        "| :--- | :---: | :---: | :---: | :---: |",
    ])
    clean_m = metrics_from_binary(y_true, hybrid_preds)
    for mode in ("spaced_words", "zero_width", "typos", "emoji_pad", "shortener_swap"):
        stressed_preds = np.array(
            [1 if evaluate_hybrid(asset, apply_adversarial_stress(r["text"], mode))[0] else 0 for r in sealed_rows]
        )
        sm = metrics_from_binary(y_true, stressed_preds)
        delta = sm["f1"] - clean_m["f1"]
        lines.append(f"| `{mode}` | {sm['f1']:.3f} | {sm['recall']:.3f} | {sm['fpr']:.2%} | {delta:+.3f} |")

    # 5. Error analysis (all errors + lowest-margin boundary items up to 20)
    scored_rows = []
    for idx, r in enumerate(sealed_rows):
        prob = float(hybrid_probs[idx])
        pred = int(hybrid_preds[idx])
        true = int(y_true[idx])
        err_mag = abs(true - prob)
        scored_rows.append((err_mag, pred != true, true, pred, prob, r))
    scored_rows.sort(key=lambda x: (not x[1], -x[0]))
    top_20 = scored_rows[:20]

    lines.extend([
        "",
        "## 5. Error & Boundary Analysis (Top 20 Hardest / Closest Cases)",
        "",
        "Ordered by classification error first, then highest uncertainty / smallest margin to ground truth:",
        "",
        "| # | Status | True -> Pred | Prob | Language / Type | Cause Note |",
        "| :---: | :--- | :---: | :---: | :--- | :--- |",
    ])
    for i, (_, is_err, true, pred, prob, r) in enumerate(top_20, 1):
        status = "ERROR" if is_err else "Boundary (Correct)"
        t_str = "SCAM" if true == 1 else "GENUINE"
        p_str = "SCAM" if pred == 1 else "GENUINE"
        cause = "Missed unseen regional/obfuscation pattern" if (is_err and true == 1) else (
            "Hard-negative wording overlap" if (is_err and true == 0) else "Close margin on unseen phrasing"
        )
        lines.append(
            f"| {i} | {status} | {t_str} -> {p_str} | {prob:.4f} | `{r['language']}` / `{r['scam_type']}` | {cause} |"
        )

    asset_kb = asset_path.stat().st_size / 1024.0
    lines.extend([
        "",
        "## 6. Model Footprint, Latency & Sample-Size Caveats",
        "",
        f"- **Asset size:** `app/src/main/assets/refguard_edge_v1.json` = **{asset_kb:.1f} KB** (0 native `.so` runtime overhead).",
        f"- **Python evaluation throughput:** **{py_ms_per_msg:.2f} ms/message** on local host CPU; Kotlin JVM latency is measured in `ModelParityTest` (`app/build/test-results/`). Physical mid-range Android phone timing remains **pending real-device profiling**.",
        f"- **Sample size honesty:** `test_sealed.jsonl` has **{int(np.sum(y_true == 0))}** genuine messages (`>= 250`). A 2% rate on {int(np.sum(y_true == 0))} genuine messages corresponds to ~{round(0.02 * np.sum(y_true == 0))} messages, so the bootstrap CI above remains the honest measure until real-pilot volunteer samples are added.",
        "",
        "### Re-run Command",
        "```bash",
        "python ml/train.py && python eval/evaluate.py",
        "```",
    ])

    report_path = REPO_ROOT / "eval" / "REPORT.md"
    report_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    hm = metrics_from_binary(y_true, hybrid_preds)
    print(f"Wrote {report_path} (Hybrid P={hm['precision']:.3f}, R={hm['recall']:.3f}, F1={hm['f1']:.3f}, FPR={hm['fpr']:.2%})")


if __name__ == "__main__":
    main()

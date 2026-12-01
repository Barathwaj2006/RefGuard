"""Train RefGuard's calibrated FNV-1a linear + structured-feature edge classifier."""

from __future__ import annotations

import json
import math
import re
import sys
from pathlib import Path
from typing import Any

import numpy as np
from scipy.sparse import csr_matrix, hstack
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import f1_score, log_loss, precision_score, recall_score
from sklearn.model_selection import StratifiedGroupKFold

ML_DIR = Path(__file__).resolve().parent
REPO_ROOT = ML_DIR.parent
SCRIPTS_DIR = ML_DIR / "scripts"
sys.path.insert(0, str(SCRIPTS_DIR))

from rule_baseline import extract_upi_and_structured_features  # noqa: E402
from text_normalizer import normalize_text  # noqa: E402

TOKEN_SPLIT_RE = re.compile(r"[\s!\"#$%&'()*+,\-./:;<=>?@\[\\\]^_`{|}~₹]+")
STRUCTURED_FEATURE_NAMES = [
    "has_upi_uri",
    "has_vpa",
    "has_amount",
    "amount_log",
    "is_collect_or_debit",
    "has_inbound_claim",
    "has_intent_inversion",
    "has_suspicious_tld",
    "has_shortener",
    "has_remote_app",
    "has_url",
    "has_pin_or_otp_request",
]


def fnv1a_32(data: bytes) -> int:
    h = 0x811C9DC5
    for b in data:
        h ^= b
        h = (h * 0x01000193) & 0xFFFFFFFF
    return h


def tokenize_features(text: str) -> list[str]:
    norm = normalize_text(text)
    if not norm:
        return []
    feats: list[str] = []
    tokens = [t for t in TOKEN_SPLIT_RE.split(norm) if t]
    for tok in tokens:
        feats.append(f"w:{tok}")
    for i in range(len(tokens) - 1):
        feats.append(f"w2:{tokens[i]}_{tokens[i + 1]}")
    padded = f" {norm} "
    length = len(padded)
    for n in (3, 4, 5):
        if length >= n:
            for i in range(length - n + 1):
                feats.append(f"c{n}:{padded[i : i + n]}")
    return feats


def vectorize_text_row(text: str, num_buckets: int) -> dict[int, float]:
    counts: dict[int, int] = {}
    for feat in tokenize_features(text):
        bucket = fnv1a_32(feat.encode("utf-8")) % num_buckets
        counts[bucket] = counts.get(bucket, 0) + 1
    if not counts:
        return {}
    tf = {b: math.log1p(c) for b, c in counts.items()}
    norm_l2 = math.sqrt(sum(v * v for v in tf.values()))
    denom = norm_l2 if norm_l2 > 1e-12 else 1e-12
    return {b: v / denom for b, v in tf.items()}


def structured_row(text: str) -> list[float]:
    f = extract_upi_and_structured_features(text)
    return [
        1.0 if f.has_upi_uri else 0.0,
        1.0 if f.has_vpa else 0.0,
        1.0 if f.has_amount else 0.0,
        float(f.amount_log),
        1.0 if f.is_collect_or_debit else 0.0,
        1.0 if f.has_inbound_claim else 0.0,
        1.0 if f.has_intent_inversion else 0.0,
        1.0 if f.has_suspicious_tld else 0.0,
        1.0 if f.has_shortener else 0.0,
        1.0 if f.has_remote_app else 0.0,
        1.0 if f.has_url else 0.0,
        1.0 if f.has_pin_or_otp_request else 0.0,
    ]


def build_feature_matrix(texts: list[str], num_buckets: int) -> csr_matrix:
    rows: list[int] = []
    cols: list[int] = []
    vals: list[float] = []
    struct_rows: list[list[float]] = []

    for r_idx, text in enumerate(texts):
        vec = vectorize_text_row(text, num_buckets)
        for b, v in vec.items():
            rows.append(r_idx)
            cols.append(b)
            vals.append(v)
        struct_rows.append(structured_row(text))

    text_mat = csr_matrix((vals, (rows, cols)), shape=(len(texts), num_buckets), dtype=np.float64)
    struct_mat = csr_matrix(np.asarray(struct_rows, dtype=np.float64))
    return hstack([text_mat, struct_mat], format="csr")


def sigmoid(z: float) -> float:
    if z >= 0:
        return 1.0 / (1.0 + math.exp(-z))
    ez = math.exp(z)
    return ez / (1.0 + ez)


def predict_from_asset(asset: dict[str, Any], text: str) -> float:
    num_buckets = int(asset["num_buckets"])
    text_weights = asset["text_weights"]
    struct_weights = asset["structured_weights"]
    logit = float(asset["bias"])

    vec = vectorize_text_row(text, num_buckets)
    for b, v in vec.items():
        logit += text_weights[b] * v

    svec = structured_row(text)
    for w, v in zip(struct_weights, svec):
        logit += w * v

    platt_z = float(asset["platt_coef"]) * logit + float(asset["platt_intercept"])
    return sigmoid(platt_z)


def load_jsonl(path: Path) -> list[dict[str, Any]]:
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]


def main() -> None:
    data_dir = ML_DIR / "data"
    train_rows = load_jsonl(data_dir / "train.jsonl")
    val_rows = load_jsonl(data_dir / "val.jsonl")

    x_train_texts = [r["text"] for r in train_rows]
    y_train = np.array([1 if r["label"] == "SCAM" else 0 for r in train_rows])
    x_val_texts = [r["text"] for r in val_rows]
    y_val = np.array([1 if r["label"] == "SCAM" else 0 for r in val_rows])

    best_cfg = None
    best_model = None
    best_score = -1.0

    for num_buckets in (4096, 8192):
        X_tr = build_feature_matrix(x_train_texts, num_buckets)
        X_va = build_feature_matrix(x_val_texts, num_buckets)
        for c_val in (0.5, 1.0, 2.0, 4.0):
            clf = LogisticRegression(C=c_val, max_iter=2000, random_state=42)
            clf.fit(X_tr, y_train)
            probs = clf.predict_proba(X_va)[:, 1]
            preds = (probs >= 0.5).astype(int)
            f1 = f1_score(y_val, preds)
            fpr = float(np.sum((preds == 1) & (y_val == 0)) / max(1, np.sum(y_val == 0)))
            score = f1 - 2.0 * max(0.0, fpr - 0.015)
            print(f"Grid buckets={num_buckets} C={c_val}: val F1={f1:.4f}, val FPR@0.5={fpr:.4f}")
            if score > best_score:
                best_score = score
                best_cfg = (num_buckets, c_val)
                best_model = (clf, X_va)

    assert best_cfg is not None and best_model is not None
    num_buckets, best_c = best_cfg
    clf, X_va = best_model
    print(f"Selected config: num_buckets={num_buckets}, C={best_c}")

    # Round exported weights before Platt calibration so calibration matches the exact serialized asset
    coef = clf.coef_[0]
    text_weights = [round(float(w), 6) for w in coef[:num_buckets]]
    struct_weights = [round(float(w), 6) for w in coef[num_buckets:]]
    bias = round(float(clf.intercept_[0]), 6)

    # Fit Platt scaling via 5-fold StratifiedGroupKFold on train (prevents overfitting val & overconfident logits)
    groups_train = np.array([r["template_cluster_id"] for r in train_rows])
    X_tr_best = build_feature_matrix(x_train_texts, num_buckets)
    oof_logits = np.zeros((len(train_rows), 1), dtype=np.float64)
    sgkf = StratifiedGroupKFold(n_splits=5)
    for tr_idx, oof_idx in sgkf.split(X_tr_best, y_train, groups_train):
        fold_clf = LogisticRegression(C=best_c, max_iter=2000, random_state=42)
        fold_clf.fit(X_tr_best[tr_idx], y_train[tr_idx])
        oof_logits[oof_idx, 0] = fold_clf.decision_function(X_tr_best[oof_idx])

    platt = LogisticRegression(C=1.0, max_iter=1000)
    platt.fit(oof_logits, y_train)
    platt_coef = round(float(platt.coef_[0][0]), 6)
    platt_intercept = round(float(platt.intercept_[0]), 6)

    prelim_asset: dict[str, Any] = {
        "model_version": "refguard_edge_v1",
        "num_buckets": num_buckets,
        "char_ngrams": [3, 4, 5],
        "word_ngrams": [1, 2],
        "structured_feature_names": STRUCTURED_FEATURE_NAMES,
        "bias": bias,
        "platt_coef": platt_coef,
        "platt_intercept": platt_intercept,
        "text_weights": text_weights,
        "structured_weights": struct_weights,
    }

    val_probs = np.array([predict_from_asset(prelim_asset, t) for t in x_val_texts])
    genuine_probs = val_probs[y_val == 0]
    scam_probs = val_probs[y_val == 1]

    # Pick high_threshold on val maximizing F1 under FPR <= 1.5%, preferring safe margin near center of valid range
    valid_thresholds = []
    best_val_f1 = -1.0
    for thresh in np.linspace(0.50, 0.85, 36):
        preds = (val_probs >= thresh).astype(int)
        fpr = float(np.sum((preds == 1) & (y_val == 0)) / max(1, np.sum(y_val == 0)))
        if fpr <= 0.015:
            f1 = f1_score(y_val, preds)
            if f1 > best_val_f1 + 1e-6:
                best_val_f1 = f1
                valid_thresholds = [float(thresh)]
            elif abs(f1 - best_val_f1) <= 1e-6:
                valid_thresholds.append(float(thresh))

    chosen_high = round(float(np.median(valid_thresholds)) if valid_thresholds else 0.65, 4)
    chosen_warning = round(max(0.30, chosen_high * 0.60), 4)
    chosen_critical = round(min(0.92, max(0.80, chosen_high + 0.15)), 4)

    prelim_asset["warning_threshold"] = chosen_warning
    prelim_asset["high_threshold"] = chosen_high
    prelim_asset["critical_threshold"] = chosen_critical

    val_preds = (val_probs >= chosen_high).astype(int)
    print(
        f"Validation calibrated (log_loss={log_loss(y_val, val_probs):.4f}) @ threshold={chosen_high}: "
        f"P={precision_score(y_val, val_preds):.4f}, "
        f"R={recall_score(y_val, val_preds):.4f}, "
        f"F1={f1_score(y_val, val_preds):.4f}, "
        f"FPR={np.sum((val_preds == 1) & (y_val == 0)) / np.sum(y_val == 0):.4%}, "
        f"max_genuine_prob={np.max(genuine_probs):.4f}, min_scam_prob={np.min(scam_probs):.4f}"
    )

    asset_path = REPO_ROOT / "app" / "src" / "main" / "assets" / "refguard_edge_v1.json"
    asset_path.parent.mkdir(parents=True, exist_ok=True)
    asset_json = json.dumps(prelim_asset, separators=(",", ":"))
    asset_path.write_text(asset_json, encoding="utf-8")
    size_kb = asset_path.stat().st_size / 1024.0
    print(f"Exported {asset_path} ({size_kb:.1f} KB)")

    # Export 50 stratified validation parity vectors (using exact serialized JSON artifact)
    reloaded = json.loads(asset_path.read_text(encoding="utf-8"))
    scam_samples = [r for r in val_rows if r["label"] == "SCAM"][:25]
    gen_samples = [r for r in val_rows if r["label"] == "GENUINE"][:25]
    parity_rows = []
    for row in scam_samples + gen_samples:
        prob = predict_from_asset(reloaded, row["text"])
        parity_rows.append(
            {
                "id": row["id"],
                "label": row["label"],
                "language": row["language"],
                "text": row["text"],
                "python_prob": prob,
            }
        )
    parity_path = data_dir / "parity_vectors.json"
    parity_path.write_text(json.dumps(parity_rows, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Exported {len(parity_rows)} parity vectors -> {parity_path}")


if __name__ == "__main__":
    main()

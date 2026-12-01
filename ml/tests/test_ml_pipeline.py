"""Automated tests for PII scrubbing, TextNormalizer parity, and split leak-freeness."""

import json
import sys
import unittest
from pathlib import Path

ML_DIR = Path(__file__).resolve().parents[1]
SCRIPTS_DIR = ML_DIR / "scripts"
DATA_DIR = ML_DIR / "data"
sys.path.insert(0, str(SCRIPTS_DIR))

from scrub_pii import has_unscrubbed_pii, scrub_pii  # noqa: E402
from text_normalizer import normalize_text  # noqa: E402


class MlPipelineTests(unittest.TestCase):
    def test_scrub_pii_removes_phones_vpas_accounts_and_names(self) -> None:
        raw = "Dear Rajesh, send Rs 5000 from account 123456789012 to scammer.loot@ybl or call +91 9876543210."
        cleaned = scrub_pii(raw)
        self.assertNotIn("Rajesh", cleaned)
        self.assertNotIn("123456789012", cleaned)
        self.assertNotIn("scammer.loot@ybl", cleaned)
        self.assertNotIn("9876543210", cleaned)
        self.assertIn("<NAME>", cleaned)
        self.assertIn("<ACCOUNT>", cleaned)
        self.assertIn("<VPA>", cleaned)
        self.assertIn("<PHONE>", cleaned)
        self.assertFalse(has_unscrubbed_pii(cleaned))

    def test_text_normalizer_matches_golden_cases(self) -> None:
        cases = json.loads((DATA_DIR / "normalizer_golden_cases.json").read_text(encoding="utf-8"))
        for idx, item in enumerate(cases):
            self.assertEqual(item["expected"], normalize_text(item["input"]), msg=f"Golden case {idx}")

    def test_splits_exist_no_template_overlap_and_no_unscrubbed_pii(self) -> None:
        required_fields = {
            "id", "text", "label", "scam_type", "language", "source", "template_cluster_id", "is_hard_negative"
        }
        splits = {}
        for name in ("train.jsonl", "val.jsonl", "test_sealed.jsonl"):
            p = DATA_DIR / name
            self.assertTrue(p.exists(), f"Missing split {p}")
            rows = [json.loads(line) for line in p.read_text(encoding="utf-8").splitlines() if line.strip()]
            self.assertGreater(len(rows), 0)
            for row in rows:
                self.assertTrue(required_fields.issubset(row.keys()))
                self.assertIn(row["label"], ("SCAM", "GENUINE"))
                self.assertFalse(has_unscrubbed_pii(row["text"]), f"PII in {name}: {row['text']}")
            splits[name] = rows

        total = sum(len(v) for v in splits.values())
        self.assertGreaterEqual(total, 4000, f"Expected >= 4000 rows, got {total}")

        for name, rows in splits.items():
            non_en = sum(1 for r in rows if r["language"] != "en") / len(rows)
            self.assertGreaterEqual(non_en, 0.30, f"Expected >=30% non-English in {name}, got {non_en:.2%}")
            scam_ratio = sum(1 for r in rows if r["label"] == "SCAM") / len(rows)
            self.assertTrue(0.35 <= scam_ratio <= 0.65, f"Unbalanced class ratio in {name}: {scam_ratio:.2%}")

        sealed_genuine = sum(1 for r in splits["test_sealed.jsonl"] if r["label"] == "GENUINE")
        self.assertGreaterEqual(sealed_genuine, 250, f"Expected >=250 genuine rows in sealed test, got {sealed_genuine}")

        # Zero template_cluster_id overlap across train, val, and test_sealed
        c_train = {r["template_cluster_id"] for r in splits["train.jsonl"]}
        c_val = {r["template_cluster_id"] for r in splits["val.jsonl"]}
        c_test = {r["template_cluster_id"] for r in splits["test_sealed.jsonl"]}
        self.assertEqual(set(), c_train & c_val, "Cluster leak between train and val")
        self.assertEqual(set(), c_train & c_test, "Cluster leak between train and test_sealed")
        self.assertEqual(set(), c_val & c_test, "Cluster leak between val and test_sealed")

        # Zero exact normalized text overlap across splits
        t_train = {normalize_text(r["text"]) for r in splits["train.jsonl"]}
        t_val = {normalize_text(r["text"]) for r in splits["val.jsonl"]}
        t_test = {normalize_text(r["text"]) for r in splits["test_sealed.jsonl"]}
        self.assertEqual(set(), t_train & t_val, "Text leak between train and val")
        self.assertEqual(set(), t_train & t_test, "Text leak between train and test_sealed")
        self.assertEqual(set(), t_val & t_test, "Text leak between val and test_sealed")

        # Sealed test set must never contain source=synthetic
        self.assertFalse(
            any(r["source"] == "synthetic" for r in splits["test_sealed.jsonl"]),
            "Synthetic rows must not be placed in test_sealed.jsonl",
        )


if __name__ == "__main__":
    unittest.main()

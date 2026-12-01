"""PII scrubber for RefGuard dataset rows prior to git commit."""

import argparse
import json
import re
from pathlib import Path

_PHONE_RE = re.compile(r"(?<!\d)(?:\+?91[\-\s]?)?[6-9]\d{9}(?!\d)")
_VPA_OR_EMAIL_RE = re.compile(r"\b[a-zA-Z0-9._\-]{2,64}@[a-zA-Z0-9.\-]{2,64}\b")
_ACCOUNT_RE = re.compile(r"(?<!\d)\d{9,18}(?!\d)")
_PAN_RE = re.compile(r"\b[A-Z]{5}\d{4}[A-Z]\b")
_AADHAAR_RE = re.compile(r"(?<!\d)\d{4}[\s\-]\d{4}[\s\-]\d{4}(?!\d)")
_GREETING_NAME_RE = re.compile(
    r"\b(Dear|Hi|Hello|Namaste|Mr\.?|Mrs\.?|Ms\.?)\s+([A-Z][a-z]{2,20})(?=[,\s!.:])"
)

_NON_NAME_GREETING_WORDS = {
    "Customer", "User", "Sir", "Madam", "Consumer", "Member", "Winner",
    "Applicant", "Subscriber", "Friend", "Team", "Consumer", "Client",
    "Cardholder", "Account", "Merchant", "Shopper"
}


def scrub_pii(text: str) -> str:
    """Replace phones, VPAs/emails, account numbers, PAN/Aadhaar, and personal names."""
    if not text:
        return ""
    s = _AADHAAR_RE.sub("<AADHAAR>", text)
    s = _PAN_RE.sub("<PAN>", s)
    s = _PHONE_RE.sub("<PHONE>", s)
    s = _VPA_OR_EMAIL_RE.sub("<VPA>", s)
    s = _ACCOUNT_RE.sub("<ACCOUNT>", s)

    def _replace_greeting(match: re.Match[str]) -> str:
        prefix, word = match.group(1), match.group(2)
        if word in _NON_NAME_GREETING_WORDS:
            return match.group(0)
        return f"{prefix} <NAME>"

    s = _GREETING_NAME_RE.sub(_replace_greeting, s)
    return s


def has_unscrubbed_pii(text: str) -> bool:
    """Return True if raw phone numbers, VPAs/emails, or 9+ digit account numbers remain."""
    if _PHONE_RE.search(text):
        return True
    if _VPA_OR_EMAIL_RE.search(text):
        return True
    if _ACCOUNT_RE.search(text):
        return True
    if _AADHAAR_RE.search(text):
        return True
    if _PAN_RE.search(text):
        return True
    return False


def main() -> None:
    parser = argparse.ArgumentParser(description="Scrub PII from text/JSONL before commit.")
    parser.add_argument("--input", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()

    out_lines: list[str] = []
    with args.input.open("r", encoding="utf-8") as f:
        for idx, line in enumerate(f):
            raw = line.strip()
            if not raw:
                continue
            if raw.startswith("{"):
                obj = json.loads(raw)
                obj["text"] = scrub_pii(obj.get("text", ""))
                out_lines.append(json.dumps(obj, ensure_ascii=False))
            else:
                out_lines.append(json.dumps({"id": f"row_{idx}", "text": scrub_pii(raw)}, ensure_ascii=False))

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text("\n".join(out_lines) + ("\n" if out_lines else ""), encoding="utf-8")
    print(f"Scrubbed {len(out_lines)} rows -> {args.output}")


if __name__ == "__main__":
    main()

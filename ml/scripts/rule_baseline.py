"""Python mirror of RefGuard's Week 1 rule-based UPI intent decoder & edge heuristic."""

import re
from dataclasses import dataclass
from urllib.parse import unquote_plus

from text_normalizer import normalize_text

_ZERO_WIDTH_RE = re.compile(r"[\u200B-\u200D\uFEFF\u00AD\u2060]")
_EMBEDDED_UPI_RE = re.compile(r"upi://(?:pay|collect)(?:\?(?:<VPA>|[^\s\"'<>])+)?", re.IGNORECASE)
_STANDALONE_VPA_RE = re.compile(r"^[a-zA-Z0-9.\-_<>]{2,256}@[a-zA-Z]{2,64}$")

_INBOUND_CLAIM_TERMS = [
    "reward", "cashback", "cash back", "prize", "won", "winner",
    "lottery", "lucky draw", "refund", "bonus", "claim", "gift",
    "subsidy", "scratch card", "credited", "receive",
    "congratulations", "voucher", "overpayment",
]
_INBOUND_CLAIM_PATTERNS = [re.compile(rf"\b{re.escape(t)}\b", re.IGNORECASE) for t in _INBOUND_CLAIM_TERMS]

_URGENCY_TRIGGERS = {
    "electricity disconnection": 0.90,
    "power cut": 0.88,
    "account blocked": 0.92,
    "account suspended": 0.90,
    "tonight 9:30": 0.85,
    "within 24 hours": 0.70,
    "immediate action": 0.75,
    "legal notice": 0.85,
    "police complaint": 0.88,
    "sim card block": 0.85,
    "kyc expired": 0.88,
    "penalty charges": 0.75,
    "urgent verification": 0.80,
    "court notice": 0.90,
}

_DECEPTIVE_REWARDS = {
    "cashback won": 0.85,
    "cashback reward": 0.80,
    "lottery prize": 0.95,
    "lucky draw winner": 0.95,
    "scratch card": 0.80,
    "electricity refund": 0.90,
    "tax refund": 0.88,
    "subsidy credited": 0.85,
    "bonus reward": 0.75,
    "congratulations you won": 0.90,
    "claim your refund": 0.85,
    "claim your prize": 0.90,
    "festive gift": 0.70,
    "free credit": 0.75,
}

_CREDENTIAL_HARVESTING = {
    "enter pin to receive": 0.98,
    "enter upi pin": 0.95,
    "share otp": 0.98,
    "send otp": 0.95,
    "submit mpin": 0.98,
    "scan to receive money": 0.95,
    "approve request to accept": 0.92,
    "verify bank details": 0.85,
    "update pan card": 0.80,
    "update aadhaar": 0.80,
    "download anydesk": 0.98,
    "download rustdesk": 0.98,
    "download teamviewer": 0.95,
}

_SUSPICIOUS_TLDS = [".tk", ".xyz", ".top", ".work", ".click", ".gq", ".ml", ".cf", ".icu", ".rest", ".link"]
_SHORTENERS = ["bit.ly/", "tinyurl.com/", "cutt.ly/", "t.co/", "rb.gy/", "is.gd/", "shorturl.at/"]
_REMOTE_APPS = ["anydesk", "rustdesk", "teamviewer", "quicksupport", "ultraviewer"]
_WHITELIST_MERCHANTS = ["swiggy@", "zomato@", "amazon@", "flipkart@", "uber@", "ola@", "myntra@"]


@dataclass
class UpiFeatures:
    has_upi_uri: bool
    has_vpa: bool
    has_amount: bool
    amount_log: float
    is_collect_or_debit: bool
    has_inbound_claim: bool
    has_intent_inversion: bool
    has_suspicious_tld: bool
    has_shortener: bool
    has_remote_app: bool
    has_url: bool
    has_pin_or_otp_request: bool


def extract_upi_and_structured_features(text: str) -> UpiFeatures:
    trimmed = _ZERO_WIDTH_RE.sub("", text or "").strip()
    match = _EMBEDDED_UPI_RE.search(trimmed)
    extracted_uri = match.group(0).rstrip(".,;)]!") if match else None
    is_vpa = extracted_uri is None and bool(_STANDALONE_VPA_RE.match(trimmed))

    payee_vpa = None
    payee_name = None
    amount = None
    note = None

    if extracted_uri:
        query = extracted_uri.split("?", 1)[1] if "?" in extracted_uri else ""
        for param in query.split("&"):
            if "=" in param:
                k, v = param.split("=", 1)
                k = k.lower()
                v = unquote_plus(v)
                if k == "pa" and v:
                    payee_vpa = v
                elif k == "pn" and v:
                    payee_name = v
                elif k == "am":
                    try:
                        amount = float(v)
                    except ValueError:
                        pass
                elif k == "tn" and v:
                    note = v
    elif is_vpa:
        payee_vpa = trimmed

    text_without_uri = trimmed.replace(extracted_uri, " ") if extracted_uri else trimmed
    vpa_prefix = payee_vpa.split("@")[0].replace(".", " ").replace("-", " ").replace("_", " ") if payee_vpa else ""
    inspect_str = " ".join(p for p in [text_without_uri, note, payee_name, vpa_prefix] if p).lower()

    has_inbound_claim = any(p.search(inspect_str) for p in _INBOUND_CLAIM_PATTERNS)
    is_collect_or_debit = extracted_uri is not None or is_vpa or ("<vpa>" in trimmed.lower() and "upi://" in trimmed.lower())
    has_intent_inversion = has_inbound_claim and is_collect_or_debit

    lower = normalize_text(trimmed)
    import math
    amount_log = math.log1p(max(0.0, amount)) / 12.0 if amount is not None else 0.0
    has_url = ("http://" in lower) or ("https://" in lower)
    has_suspicious_tld = any(tld in lower for tld in _SUSPICIOUS_TLDS)
    has_shortener = any(s in lower for s in _SHORTENERS)
    has_remote_app = any(r in lower for r in _REMOTE_APPS)
    has_pin_or_otp = bool(re.search(r"\b(upi pin|mpin|enter pin|share otp|send otp)\b", lower))

    return UpiFeatures(
        has_upi_uri=extracted_uri is not None,
        has_vpa=(payee_vpa is not None) or ("<vpa>" in lower),
        has_amount=amount is not None,
        amount_log=min(1.0, amount_log),
        is_collect_or_debit=is_collect_or_debit,
        has_inbound_claim=has_inbound_claim,
        has_intent_inversion=has_intent_inversion,
        has_suspicious_tld=has_suspicious_tld,
        has_shortener=has_shortener,
        has_remote_app=has_remote_app,
        has_url=has_url,
        has_pin_or_otp_request=has_pin_or_otp,
    )


def classify_rule_baseline(text: str) -> tuple[str, int]:
    """Return (risk_level, risk_score) using the Week 1 rule baseline."""
    feats = extract_upi_and_structured_features(text)
    lower = text.lower()
    score = 0.0

    if feats.has_intent_inversion:
        score += 92.0

    for trig, w in _URGENCY_TRIGGERS.items():
        if trig in lower:
            score += w * 40.0
    for rew, w in _DECEPTIVE_REWARDS.items():
        if rew in lower:
            score += w * 35.0
    for harv, w in _CREDENTIAL_HARVESTING.items():
        if harv in lower:
            score += w * 50.0
    if feats.has_suspicious_tld:
        score += 60.0

    if any(m in lower for m in _WHITELIST_MERCHANTS) and not feats.has_intent_inversion:
        score = 5.0

    risk_score = max(5, min(99, int(score)))
    if risk_score >= 80:
        return "CRITICAL", risk_score
    if risk_score >= 60:
        return "HIGH", risk_score
    if risk_score >= 35:
        return "WARNING", risk_score
    return "SAFE", risk_score

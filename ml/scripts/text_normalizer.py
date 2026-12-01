"""Shared text normalization specification mirrored identically in TextNormalizer.kt."""

import re
import unicodedata

_ZERO_WIDTH_RE = re.compile(r"[\u200B-\u200D\uFEFF\u00AD\u2060]")
_SPACED_LETTERS_RE = re.compile(
    r"(?:^|(?<=[^a-z0-9]))([a-z](?:[\s.\-_]+[a-z]){2,})(?=$|[^a-z0-9])"
)
_SEPARATOR_RE = re.compile(r"[\s.\-_]+")
_WHITESPACE_RE = re.compile(r"\s+")


def normalize_text(text: str) -> str:
    """Normalize input text identically to com.refguard.platform.text.TextNormalizer."""
    if not text:
        return ""
    nfkc = unicodedata.normalize("NFKC", text)
    no_zw = _ZERO_WIDTH_RE.sub("", nfkc)
    lowered = no_zw.lower()
    joined = _SPACED_LETTERS_RE.sub(lambda m: _SEPARATOR_RE.sub("", m.group(1)), lowered)
    return _WHITESPACE_RE.sub(" ", joined).strip()

#!/usr/bin/env python3
"""Encode gray-flow secrets for DriftPacked.kt.

Must stay in sync with DriftMixer.SEED_PHRASE and DriftMixer.STREAM_LEN.
Run from the project root:

    python tools/pack_secrets.py

Paste the printed intArrayOf lines into DriftPacked.kt.
Do not commit filled AppsFlyer / Firebase plaintext.
"""

from __future__ import annotations

# Mirror DriftMixer.kt exactly. [FINGERPRINT]
SEED_PHRASE = "nQ8!vL2kWp"
STREAM_LEN = 33

PLAINTEXT = {
    "CONFIG_ENDPOINT_BYTES": "https://treasurefllow.com/config.php",
    # Fill locally before running; do not commit real keys.
    "ATTRIBUTION_KEY_BYTES": "",
    "MESSAGING_PROJECT_BYTES": "",
    "CHROME_VERSION_BYTES": "149.0.7618.84",
    "WEBKIT_VERSION_BYTES": "537.36",
}


def stream() -> list[int]:
    h = 0x811C9DC5
    for c in SEED_PHRASE:
        h = (h ^ ord(c)) & 0xFFFFFFFF
        h = (h * 0x01000193) & 0xFFFFFFFF
    state = h if h else 0x9E3779B9
    out: list[int] = []
    for _ in range(STREAM_LEN):
        state = (state ^ ((state << 13) & 0xFFFFFFFF)) & 0xFFFFFFFF
        state = (state ^ (state >> 17)) & 0xFFFFFFFF
        state = (state ^ ((state << 5) & 0xFFFFFFFF)) & 0xFFFFFFFF
        out.append((state >> 16) & 0xFF)
    return out


def pack(plaintext: str) -> list[int]:
    s = stream()
    return [(ord(ch) ^ s[i % STREAM_LEN] ^ (i & 0xFF)) & 0xFF for i, ch in enumerate(plaintext)]


def fmt(values: list[int]) -> str:
    if not values:
        return "intArrayOf()"
    chunks: list[str] = []
    row: list[str] = []
    for i, b in enumerate(values):
        row.append(str(b))
        if len(row) == 12 or i == len(values) - 1:
            chunks.append("        " + ", ".join(row) + ",")
            row = []
    body = "\n".join(chunks).rstrip(",")
    return "intArrayOf(\n" + body + "\n    )"


def main() -> None:
    ks = stream()
    print(f"seed={SEED_PHRASE!r}  stream_len={STREAM_LEN}")
    for name, plain in PLAINTEXT.items():
        encoded = pack(plain)
        print(f"\n// Plaintext length={len(plain)}")
        print(f"val {name} = {fmt(encoded)}")
        decoded = "".join(
            chr((b ^ ks[i % STREAM_LEN] ^ (i & 0xFF)) & 0xFF) for i, b in enumerate(encoded)
        )
        assert decoded == plain, f"round-trip failed for {name}"


if __name__ == "__main__":
    main()

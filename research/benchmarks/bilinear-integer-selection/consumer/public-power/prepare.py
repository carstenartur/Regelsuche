"""Relocate the pinned consumer and replace its two public-exponent calls."""
from hashlib import sha256
from pathlib import Path
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as archive:
    data = archive.read("org/bouncycastle/crypto/bls/Fp2Element.java")
if sha256(data).hexdigest() != "b59fd659daf0de62923b1f3be85dfe0329aa45fb43add8a28b6befa8e4517a85":
    raise ValueError("unexpected Bouncy Castle 1.85.2 Fp2Element source")
source = data.decode("utf-8")
for before, after in (
    ("package org.bouncycastle.crypto.bls;", "package transfer;"),
    ("BLS12_381G1.Q", "org.bouncycastle.crypto.bls.Fp2Element.P"),
    ("= modPow(pMinus3Over4);", "= PowerTrial.raise(this, pMinus3Over4);"),
    ("= ONE.add(alpha).modPow(pMinus1Over2);", "= PowerTrial.raise(ONE.add(alpha), pMinus1Over2);"),
):
    if source.count(before) != 1:
        raise ValueError(f"unexpected consumer entry: {before}")
    source = source.replace(before, after)
source = source.replace("Fp2Element", "PowerField").replace(
    "org.bouncycastle.crypto.bls.PowerField.P", "org.bouncycastle.crypto.bls.Fp2Element.P")
Path(sys.argv[2]).write_text(source, encoding="utf-8")

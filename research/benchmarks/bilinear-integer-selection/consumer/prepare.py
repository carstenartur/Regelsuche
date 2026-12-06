"""Build a relocated benchmark copy of bcprov 1.85.2 replacing only its Fp2 multiplication."""
import hashlib
from pathlib import Path
import re
import sys
from zipfile import ZipFile

sources, plans, output = map(Path, sys.argv[1:])
with ZipFile(sources) as jar:
    original = jar.read("org/bouncycastle/crypto/bls/Fp2Element.java")
if hashlib.sha256(original).hexdigest() != "b59fd659daf0de62923b1f3be85dfe0329aa45fb43add8a28b6befa8e4517a85":
    raise ValueError("unexpected Bouncy Castle 1.85.2 Fp2Element source")
matches = re.findall(r"static BigInteger\[\] selected381\(BigInteger\[\] x, BigInteger\[\] y\) \{\n(.*?)\n    \}", plans.read_text(), re.S)
if len(matches) != 1:
    raise ValueError("missing unique SDK output")
body = matches[0]
for array, receiver in [("x", ""), ("y", "other.")]:
    for i in (0, 1):
        body = body.replace(f"{array}[{i}]", f"{receiver}c{i}")
body, count = re.subn(r"return new BigInteger\[\] \{(v\d+), (v\d+)\};", r"return new TrialField(\1.mod(P), \2.mod(P));", body)
if count != 1:
    raise ValueError("unexpected generated outputs")
source = original.decode().replace("package org.bouncycastle.crypto.bls;", "package transfer;").replace("Fp2Element", "TrialField").replace("BLS12_381G1.Q", "org.bouncycastle.crypto.bls.Fp2Element.P")
source, count = re.subn(r"(public TrialField mul\(TrialField other\)\n    \{)\n.*?\n    }", lambda match: match[1] + "\n" + body + "\n    }", source, flags=re.S)
if count != 1:
    raise ValueError("unexpected multiplication entry")
output.write_text(source)

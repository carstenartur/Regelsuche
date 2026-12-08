# Width 401 confirmation protocol

The frozen four-, five- and six-row operator file has SHA-256 `7be8c66f37d93be9ee2b35741a716ed527e850ce8051514242c9065384e69e13`. The exploratory modular winding data had maximum width 340. For six rows, extrapolate by the operator to width 401, compare the exact integer with the independent-of-fit winding/CRT source, and compare two residues with the separately derived Pfaffian matching sum (998244353 and 1004535809). Report the full outcome including any discrepancy. Width 401 and the method are fixed before either source computation at this width. The internal windows 241–250 and the earlier inspected 251/340 probes are development checks.

## Zusätzliche Prüfstellen der einfachen Summe

[Vorab festgelegter Commit](https://github.com/carstenartur/Regelsuche/commit/63a91bb1810850b7c530b2267540b3835ae09921)

The six-row operator is frozen in file SHA-256 `7be8c66f37d93be9ee2b35741a716ed527e850ce8051514242c9065384e69e13`. After a prototype single-sum evaluation at widths through 10000, freeze one new width, **10007**, and compare the modular continuation from indices 1–4 against direct evaluation of the one-index source separately modulo 998244353 and 1004535809. Include every width 1..1024 as development cases at both primes. No missing or singular comparison is a success. For an additional end-to-end integer comparison, fix width 2001 and reconstruct the count with enough prime images to exceed the row-word upper bound, then compare to exact continuation. The full natural number at 2001 has not been reconstructed before this protocol.

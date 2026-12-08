# Thompsons Wurzel und die Rangfolge zulässiger Offsetmengen

[Deutsch](index.html) · [English](english.html)

## Rechnung wiederholen / Reproduce the census

Ein Download von [verify.py](verify.py) genügt. Das Programm nutzt ausschließlich die Python-Standardbibliothek und braucht weder Zugang zu Primachsenraum noch zusätzliche Daten. Download the single verifier and run it with Python 3.8 or later. Every check also runs under Python’s optimization flag.

```sh
python3 verify.py
```

```text
Census: 364545. Certified prefixes: parity 70731, modulo three 98057, Thompson 102293.
First disagreement: 128291. Entrant lex rank: 136809. Displaced global rank: 128323.
All enclosures, endpoint signs, 57559 adjacent comparisons and the finite reversal passed.
```

The program generates the greedy prefix through 232, brackets both critical roots with integers, and checks a pointwise order reversal at 3/4. The proof in the note constructs a reversal for *every* weight strictly above Thompson’s root.

The finite census starts at zero and appends even offsets through 60. At most 31 offsets can be selected, so it suffices to check primes up to 31. Once an occupied residue mask covers a prime, every superset fails. Visiting children before the current set gives include-first lexicographic order. The verifier checks the descending bit codes, counts the sets, and checks the exact sign for each set at each endpoint of both enclosures. The parity comparison uses an integer square.

To verify the first disagreement, the program brackets the entrant’s root between 3232981595/2³² and 3232981596/2³². All 128,290 earlier sets exceed unit mass at the lower endpoint. Every remaining set except the proposed entrant lies below unit mass at the upper endpoint. For each adjacent pair A, B after the last parity rank, the program checks that the first difference d is the last chosen offset of A and that the mass of A is at least the mass of B at the upper endpoint. After division by x^(d+1), the difference is one minus a sum of strictly positive powers. It is positive at the strictly smaller root of A, including when the sum is empty. This certifies the order within the prefix. A separate pair of endpoints isolates the displaced candidate with exactly 128,322 sets ahead and 236,222 behind. All arithmetic relevant to certification uses integers or rational numbers.

The equilibrium rank and the fixed-weight order are different comparisons. The proof establishes the sharp universal threshold for the latter. The finite census shows how far the former remains correct on the specified window.

## PDF aus dem HTML bauen / Build the PDFs

Die beiden datierten PDFs werden aus den vollständigen HTML-Fassungen erzeugt. The optional PDF build uses Python, ReportLab and the DejaVu Serif font family. If the DejaVu fonts are outside the usual Linux directory, set `DEJAVU_FONT_DIR` to the directory containing the four DejaVuSerif TTF variants. From this directory run

```sh
python3 build_pdfs.py
```

[Deutsche PDF](thompsons-wurzel-v1.pdf) · [English PDF](thompson-order-v1.pdf)

# Thompsons Wurzel und die Rangfolge zulässiger Offsetmengen

[Deutsch](index.html) · [English](english.html)

## Rechnung wiederholen / Reproduce the census

Ein Download von [verify.py](verify.py) genügt. Das Programm nutzt ausschließlich die Python-Standardbibliothek und braucht weder Zugang zu Primachsenraum noch zusätzliche Daten. Download the single verifier and run it with Python 3.8 or later. Every check also runs under Python’s optimization flag.

```sh
python3 verify.py
```

```text
Census: 364545. Certified prefixes: parity 70731, modulo three 98057, Thompson 102293.
Offset-34 mask: 168301. All 364545 decisions agree at both Thompson endpoints.
First disagreement: 128291. Entrant lex rank: 136809. Displaced global rank: 128323.
All enclosures, endpoint signs, 57559 adjacent comparisons and the finite reversal passed.
```

The program generates the greedy prefix through 232, brackets both critical roots with integers, and checks a pointwise order reversal at 3/4. The proof in the note constructs a reversal for *every* weight strictly above Thompson’s root.

The finite census starts at zero and appends even offsets through 60. At most 31 offsets can be selected, so it suffices to check primes up to 31. Once an occupied residue mask covers a prime, every superset fails. Visiting children before the current set gives include-first lexicographic order. The verifier checks the descending bit codes, counts the sets, and checks the exact sign for each set at each endpoint of both enclosures. The parity comparison uses an integer square.

## Der universelle Offsettest / The universal cutoff

For an already admissible set containing zero, obtain the binary indicator of 0, 2, …, 34 with offset 0 at the most significant position. Fill absent positions with zero through the fixed last position. In Python the direct test is `below_thompson_root(thompson_prefix_mask(offsets))`, where `offsets` is a set. The integer threshold is 168301. The verifier checks the two small residue obstructions at 36 and 38, the uniform positive and negative mass margins, the impossibility of deciding through 33, and every mask decision against both rational Thompson endpoints over the entire 60-window census.

The [independent verifier](verify_offset34.py) starts from all 131072 binary prefixes with 0 fixed. It finds 2482 admissible prefixes through 34. Exactly 895 qualify and 1587 fail. The sole prefix undecided by the unrestricted even tail beyond 34 is the threshold pattern with 34 removed. Its obstructions at 36 and 38 settle the decision for all extensions. Run the separate standard-library program with

```sh
python3 verify_offset34.py
```

## Einzelne Positionen abfragen / Querying one offset at a time

Für eine bereits als zulässig bekannte endliche Menge mit kleinstem Offset 0 reichen fünf Muster aus. Enthält sie eines der Muster `{2}`, `{4, 6}`, `{4, 10, 12}`, `{4, 10, 16}` oder `{4, 10, 18, 22, 24, 28, 30, 34}`, so greift das Rangkriterium. Jedes dieser fünf Muster ist bezüglich Inklusion minimal. Die gemeinsame 0 ist hier weggelassen.

The function [thompson_qualified](verify_queries.py) accepts a membership predicate. Its next query depends on earlier answers, and it makes at most eight calls. Eight calls are necessary on the last minimal pattern, since removing any of its eight offsets changes the result. A fixed list of queries needs precisely twelve offsets. These bounds count individual membership queries, assuming admissibility and the presence of zero. For an already packed prefix the comparison with 168301 still suffices.

```python
from verify_queries import thompson_qualified

offsets = {0, 4, 10, 16}
print(thompson_qualified(offsets.__contains__))  # True
```

Der folgende Prüfer vergleicht die fünf Muster und den adaptiven Test für alle 2.482 zulässigen Präfixe mit einem unabhängigen Test aus rationalen Massenschranken für sämtliche zulässigen Fortsetzungen. Run locally with Python 3 and the standard library.

```sh
python3 verify_queries.py
```

## Der erste Rangtausch / The first rank reversal

To verify the first disagreement, the program brackets the entrant’s root between 3232981595/2³² and 3232981596/2³². All 128,290 earlier sets exceed unit mass at the lower endpoint. Every remaining set except the proposed entrant lies below unit mass at the upper endpoint. For each adjacent pair A, B after the last parity rank, the program checks that the first difference d is the last chosen offset of A and that the mass of A is at least the mass of B at the upper endpoint. After division by x^(d+1), the difference is one minus a sum of strictly positive powers. It is positive at the strictly smaller root of A, including when the sum is empty. This certifies the order within the prefix. A separate pair of endpoints isolates the displaced candidate with exactly 128,322 sets ahead and 236,222 behind. All arithmetic relevant to certification uses integers or rational numbers.

The equilibrium rank and the fixed-weight order are different comparisons. The proof establishes the sharp universal threshold for the latter. The finite census shows how far the former remains correct on the specified window.

## PDF aus dem HTML bauen / Build the PDFs

Die beiden datierten PDFs werden aus den vollständigen HTML-Fassungen erzeugt. The optional PDF build uses Python, ReportLab and the DejaVu Serif font family. If the DejaVu fonts are outside the usual Linux directory, set `DEJAVU_FONT_DIR` to the directory containing the four DejaVuSerif TTF variants. From this directory run

```sh
python3 build_pdfs.py
```

**Fassung 2 · 8. Dezember 2026.** Mit den fünf minimalen Mustern und dem optimalen Abfrageverfahren. [Deutsche PDF](thompsons-wurzel-v2.pdf) · [English PDF](thompson-order-v2.pdf)

**Fassung 1 · 8. Dezember 2026.** Rangfolge und Test bis Offset 34. [Deutsche PDF](thompsons-wurzel-v1.pdf) · [English PDF](thompson-order-v1.pdf)

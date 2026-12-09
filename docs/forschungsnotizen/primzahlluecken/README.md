# Die kleinste wiederkehrende Primzahllücke · The least recurring prime gap

Fassung 1 vom 8. Dezember 2026. [Deutsch](index.html) · [English](english.html) · [Deutsches PDF](primzahlluecken-v1.pdf) · [English PDF](golomb-keller-prime-gaps-v1.pdf)

## Zahlen nachrechnen · Reproduce the numerical results

Im Verzeichnis dieser Notiz mit Python 3.9 oder neuer ausführen. Run from this directory using Python 3.9 or later. The standard library suffices. All inputs are in the source file.

```sh
python3 verify.py
```

```text
n=2, q=5: ceiling 4 at s=2; ceiling 5 at s=3
G4: 39 offsets through 256; 0.30339910734628192908 < b < 0.30339910734628206453
0.02170167756807772614 < a(177) < 0.02170167756807772615
0.01662100101799476452 < a(247) < 0.01662100101799476453
123 bands; adjacent distance > 0.00005478 > 1/20000
```

Für das Aufrundungsbeispiel mit $q=5$ summiert der Prüfer die zu 6 teilerfremden Beiträge von 5 bis 64 in rationaler Arithmetik. Die Summe über alle größeren ganzen Zahlen ist höchstens $64^{1-s}/(s-1)$ und schließt damit auch den gefilterten Rest nach oben ein.

Der Prüfer konstruiert den Greedy-Präfix mit Mindestabstand vier bis Offset 256 neu. Für eine Probemenge mit $m$ Elementen prüft er sämtliche Primmoduln bis $m$. Die Masse des unberechneten Restes wird durch eine geometrische Reihe über alle geraden Offsets ab 258 eingeschlossen. Die positive Reihe für $-\log x$ mit expliziter Restschranke überträgt das Ergebnis auf den Exponenten. Die Tabellenwerte und Abstände der 123 möglichen Lücken werden mit rationalen Einschließungen der Exponentialfunktion kontrolliert. Die Aussagen über unendliche Mengen folgen aus den Beweisen im Text.

For the ceiling example at $q=5$, the verifier sums the terms from 5 through 64 coprime to 6 over the rationals. The integral $64^{1-s}/(s-1)$ bounds the full integer tail from above, and hence also the filtered tail.

The verifier reconstructs the minimum-spacing-four greedy prefix through offset 256. For a trial set of size $m$, it tests every prime modulus up to $m$. A geometric series over even offsets from 258 bounds the uncomputed tail. The positive series for $-\log x$ with an explicit remainder bound gives the corresponding exponent enclosure. The verifier also checks the example table, all 123 possible gap bands and their separation. Decimal bisection proposes endpoints. Odd- and even-degree Taylor polynomials evaluated over the rationals certify their signs. The arguments covering infinite sets are given in the note.

## Lesefassungen erzeugen · Build the reader editions

[de.md](de.md) und [en.md](en.md) sind die redaktionellen Quellen. Die HTML-Seiten enthalten natives MathML und verwenden das gemeinsame Stylesheet des Forschungsbereichs. Die PDFs werden aus denselben Texten als A4-Dokumente gesetzt. `build.py` benötigt Python 3, Pandoc 3 und für die PDFs pdfLaTeX mit den üblichen Mathematik-, Tabellen-, Farb- und Hyperlink-Paketen sowie Latin Modern. Für die fertigen Lesefassungen sind diese Werkzeuge nicht erforderlich.

The German and English Markdown files are the editorial sources. The HTML pages use native MathML and the research collection's stylesheet. The PDF versions typeset the same text on A4 paper. Regeneration requires Python 3 and Pandoc 3. PDF regeneration also needs a working pdfLaTeX installation with standard math, table, colour and hyperlink packages and Latin Modern fonts.

```sh
python3 build.py --html-only
python3 build.py
```

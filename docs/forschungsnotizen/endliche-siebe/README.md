# Endliche Siebe · Finite sieves

Regelsuche · 28. Dezember 2026 · v1 · [Katalog](../README.md) · [HTML](index.html) · [Prüfsummen](SHA256SUMS) · [Quellpaket / Evidence](evidence-2026-12-28-v1.zip)

| Ergebnis / Result | Deutsch | English | Prüfung / Check |
|---|---|---|---|
| Drei größere Lücken bei Primorialen · h(100) ≥ 2058 · h(150) ≥ 3562 · h(200) ≥ 5190 | [DE](papers/ordinary-de.md) · [PDF](papers/ordinary-2026-12-28-v1-de.pdf) | [EN](papers/ordinary.md) · [PDF](papers/ordinary-2026-12-28-v1-en.pdf) | [Lean](lean/PrimorialGaps.lean) · [Test](jacobsthal.js) |
| Paarweise Überdeckung bis 79 · h₂(22) ≥ 2742 | [DE](papers/paired-de.md) · [PDF](papers/paired-2026-12-28-v1-de.pdf) | [EN](papers/paired.md) · [PDF](papers/paired-2026-12-28-v1-en.pdf) | [Lean](lean/PrimorialGaps.lean) · [Test](papers/review/controls.js) |
| Durchmesser zulässiger Tupel · H(632) ≥ 4278 · H(1000) ≥ 6818 | [DE](papers/diameters-de.md) · [PDF](papers/diameters-2026-12-28-v1-de.pdf) | [EN](papers/diameters.md) · [PDF](papers/diameters-2026-12-28-v1-en.pdf) | [Lean](lean/Blocks632.lean) · [Test](audit632.js) |

## Einordnung

Die [frühere Jacobsthal-Notiz](../jacobsthal/index.html) betrifft asymptotische Obergrenzen. Die beiden neuen Arbeiten enthalten konkrete Untergrenzen. Die paarweise Optimalaussage gilt nur bei festgehaltenen alten Klassen und unverändertem Kernintervall. Die dritte Arbeit verbessert 57 Einträge der [Vergleichstabelle](comparison.csv). Sie setzt die angegebenen Literaturwerte voraus. Priorität und unabhängige Begutachtung bleiben offen.

The [earlier Jacobsthal note](../jacobsthal/english.html) discusses asymptotic upper bounds. The two new notes establish finite lower bounds. The paired optimality claim applies only to the two frozen patterns with the original interval retained. The third paper improves 57 lower bounds relative to the specified dataset. It uses historical input bounds. No claim of global priority or optimality is made.

## Java-Kern / Java core

[Periodische Überdeckungen und geordnete Platzierungen](../../research/periodic-selection.md) beschreibt die allgemeinen Suchverfahren `ResidueCoverSearch` und `PeriodicSelection` in Regelsuche. Die hier dokumentierten Zeugen lassen sich unabhängig davon mit den beigefügten Prüfprogrammen kontrollieren.

The [Java implementation](../../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/modular/) provides reusable residue selection and spacing constraints. The verification scripts below run independently of the Java search.

## Reproduktion / Reproduction

Im entpackten Quellpaket oder in diesem Ordner mit Node.js und Lean 4.33.1 unter Linux ausführen. Die PDF- und HTML-Ausgaben sind separate Downloads. Die Prüfsummen gelten für die veröffentlichte Ausgabe vor dem erneuten Bauen.

Run in this directory or in the extracted evidence archive. Use Node.js and the matching Lean 4.33.1 toolchain on Linux. PDFs and HTML pages are separate downloads. Verify the distributed editions before rebuilding.

```sh
node papers/review/verify.js
node papers/review/controls.js
node jacobsthal.js --replay | diff -u jacobsthal.txt -
node bounds.js | diff -u bounds.csv -
node wheel.js | diff -u wheel.csv -
node blocks.js | diff -u blocks.txt -
node papers/controls.js | diff -u papers/controls.txt -
node papers/audit-ranks.js
node audit632.js | diff -u audit632.txt -
lean lean/PrimorialGaps.lean
lean lean/RankBounds.lean
bash lean/verify632.sh
```

[Zeugen und Gegenproben / Witness checks](papers/review/expected.txt) · [Rangprüfung / Rank replay](papers/audit-ranks.txt) · [H632](lean/H632-check.txt) · [Sieb / Sieve](lean/Sieve632.lean) · [Normierung / Normalization](lean/Bridge632.lean)

Für die zusätzliche Quellenprüfung von 404 Größen erhält `papers/audit-ranks.js` als Argument die in der dritten Arbeit zitierte CSV-Datei. Der [Lean-Satz](lean/Blocks632.lean) hat die Form `Historical → Lower 632 4278`. Die frühere externe Klassifikation entfällt. Die Eingaben bis 385 und die Vertrauensbasis von `native_decide` bleiben ausdrücklich ausgewiesen.

For the optional source comparison pass the pinned reference CSV from paper 3 to `papers/audit-ranks.js`. The theorem at 632 requires only the specified smaller diameter bounds through 385. The Lean evaluations use `native_decide`, which trusts native compilation and the runtime.

## Satz / Typesetting

```sh
npm install --ignore-scripts --no-save playwright-core@1.55.0 katex@0.16.22 markdown-it@14.1.0
python3 -m pip install pymupdf==1.26.5 pillow==11.3.0
node build.cjs
python3 package.py
```

Chrome unter `/usr/bin/google-chrome` oder über `CHROME`. Das Skript baut sechs Lesefassungen, sechs PDFs und das Prüfarchiv. Browser, Schriftarten und Zeitstempel können die erzeugten Bytes ändern.

Set `CHROME` to the Chrome executable if necessary. The scripts build the six reading pages, six PDFs and the evidence archive. Browser versions, fonts and timestamps may change the output bytes.

## Herkunft / Provenance

Die drei Arbeiten entstanden im Projekt Primachsenraum und wurden am 28. Dezember 2026 für Regelsuche zweisprachig bearbeitet. OpenAI Codex war wesentlich an den mathematischen Herleitungen beteiligt, erstellte die Prüfprogramme und Lean-Formalisierungen und bearbeitete Texte und Übersetzungen. Die Rechenläufe und ihre Protokolle dienen der technischen Kontrolle. Eine unabhängige fachliche Begutachtung steht aus.

The derivations used substantial AI assistance. OpenAI Codex developed the checking code and formalizations and prepared the manuscripts and translations. The retained results document automated verification. Independent mathematical review is pending. [AI policy](https://github.com/carstenartur/Regelsuche/blob/main/docs/ai-use.md).

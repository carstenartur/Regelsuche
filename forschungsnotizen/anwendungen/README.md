# Fünf Fachgebiete: geprüfte Anwendungen und ihre Grenzen

Stand: 29. November 2026. [Lesefassung](index.html) · [PDF](anwendungen-v1.pdf) · [Reproduktionspaket](anwendungen-nachweis.zip).

Diese Ergänzung setzt die Empfehlungen aus der fachübergreifenden Prüfung an konkreten, nachrechenbaren Beispielen um. Der untersuchte mathematische Kern ist Regelsuche am Commit `2f50f20afea42e0a8a2f7555d52b9ed18f3cd8df`; die Anwendung fügt keine mathematischen Verfahren zum Kern hinzu. Die Veröffentlichungen liefern die Modellgrundlagen, die hiesigen Programme die ausdrücklich bezeichneten eigenen Rechnungen.

| Empfehlung | Umsetzung | Befund |
|---|---|---|
| Analytische Entwürfe kritisch prüfen | [Mathematischer Prüfbericht](mathematik/review.md), [unabhängiger rationaler Nachrechner](mathematik/check_review.py), [Primachsenrekord v2](../primachsenrekord/) | Kein tragender Fehler im geprüften Umfang gefunden. Definition aller ersten Gewinnerexponenten präzisiert. Externe Fachbegutachtung, Prioritätsprüfung und eigene Lean-Formalisierung bleiben offen. |
| Veröffentlichtes Pflanzenmodell ausführen | [Mimulus-Consumer und Methoden](biology/README.md), korrigierte Parameter von 2017 | Universell minimale Ordnung zwei; 80 Werte exakt geprüft. Die direkte Rechnung ist in beiden Profilen günstiger. |
| Kleines veröffentlichtes Stoffwechselmodell prüfen | Zwei veröffentlichte MONGOOSE-Lehrnetzwerke, [Originalmodelle und Szenarien](biology/models.json), [tatsächliche LP-Zeugen](biology/results.json) | Optima 5, 10 und 0 sowie ein unzulässiger Mindestwachstumsfall; unabhängige Bruchprüfung und HiGHS stimmen überein. Kein organismusspezifisches Modell behauptet. |
| Greedy-Gitter mit vollständigen Kandidaten vergleichen | [Alle Kandidaten](physics/csl_candidates.tsv), [Einzelfälle](physics/csl_comparison.tsv), [Zusammenfassung](physics/csl_summary.tsv) | Bei gleicher Zellgrenze verliert die Auswahl Annäherungsqualität. Gleiche Kandidatenzahl wird gesondert verglichen. Keine allgemeine Überlegenheit oder Beschleunigung. |
| Σ61 mit chemischer Basis rekonstruieren | [Ideale Geometrie](physics/registry.svg), [rationale Koordinaten](physics/registry.tsv) | Drehrichtung und CSL-Basis konsistent, lokale Sr/Ti/O-Koinzidenzen geprüft. Keine erfundenen publizierten Translationen oder DFT-Reproduktion. |
| κ als Robustheitsmaß ausarbeiten | [Herleitung und Modellannahmen](physics/README.md), [Intervallresultate](physics/results.json), [chemische Szenarien](physics/chemical_scenarios.tsv) | Riemann-Gas: vollständiger 706-Zustände-Vergleich zertifiziert. Chemie: Unsicherheit von K verändert die sichere Reaktionsrichtung und den Radius. Aktivitäten sind gewählte Beispiele. |
| Forschungsnotizen ergänzen | Neue Lesefassung/PDF, Version 2 der Primachsenrekord-Notiz, Verlinkung und Strategien-Index | Ältere PDF-Fassungen bleiben erhalten; Quellen und Prüfgrenzen sind dokumentiert. |

## Reproduktion

Vom Wurzelverzeichnis eines vollständigen Regelsuche-Checkouts aus:

```bash
python3 docs/forschungsnotizen/anwendungen/physics/reproduce.py
python3 docs/forschungsnotizen/anwendungen/physics/test_reproduce.py
python3 docs/forschungsnotizen/anwendungen/mathematik/check_review.py
python3 docs/forschungsnotizen/primachsenrekord/fixed_basis_grid.py
python3 docs/forschungsnotizen/primachsenrekord/test_first_exponent.py
python3 docs/forschungsnotizen/anwendungen/biology/verify_biology.py
```

Die ersten fünf Aufrufe benötigen nur die Python-Standardbibliothek. Die Biologieprüfung liest die archivierte Java-Ausgabe und verwendet `fractions.Fraction` sowie SciPy/HiGHS; sie ruft keinen Regelsuche-Prüfer auf. Der zusätzliche Java-Lauf verwendet den vorhandenen mathematischen Kern und das LP-SDK:

```bash
BIO_JAVA_HOME=/pfad/zum/jdk-25 \
BIO_DEPENDENCY_ROOT=/pfad/zum/maven-repository \
bash docs/forschungsnotizen/anwendungen/biology/run.sh
```

Die genauen Jackson-Versionen, alternative Klassenpfadangabe, Python-Version und der Umfang der Compilerprüfung stehen in der [Biologie-Anleitung](biology/README.md). Der neue Consumer wird separat mit `-Xlint:all -Werror` kompiliert; nur beim vorherigen Übersetzen seiner bestehenden Abhängigkeiten sind die dort dokumentierten `serial`- und `try`-Warnungen ausgenommen. Dies ist keine Behauptung über einen vollständigen Projekt-Build.

`physics/reproduce.py` erzeugt die Tabellen, Intervallresultate und die Zeichnung neu. `biology/run.sh` ersetzt `results.json` durch die tatsächliche neue Java-Ausgabe. Die Biologieprüfung schreibt den diagnostischen numerischen Vergleich in `scipy-baseline.json`. Laufzeiten dürfen zwischen Durchläufen variieren. Ihre Einmalmessung ist kein statistischer Leistungsnachweis. Mathematische Ergebniswerte, Kandidatenlisten und Zertifikate sind separat nachprüfbar.

Das ZIP enthält diese Forschungsnotiz und ihre kleinen Prüfprogramme; die Biologie-Neuberechnung benötigt weiterhin den vollständigen Quellcheckout. Es enthält keine Kopie des gesamten Regelsuche-Kerns und keine fremden Publikationstexte. Die Primärquellen sind in den jeweiligen Teilanleitungen verlinkt.

## Status

Die Rechenprüfungen belegen die angegebenen endlichen und modellgebundenen Aussagen. Die schriftliche Gegenprüfung ersetzt keine externe Begutachtung. Sie verwendet die zitierten mathematischen Sätze als Voraussetzungen. Die populationsbiologischen Parameter sind Schätzungen, die chemischen Aktivitätsquotienten ausdrücklich hypothetische Szenarien und die Stoffwechselnetze veröffentlichte Lehrbeispiele.

Carsten Hammer initiierte das Projekt. Herleitungen, Quellenprüfung, Programme, interne Gegenprüfungen und Redaktion wurden mit erheblicher KI-Unterstützung erarbeitet.

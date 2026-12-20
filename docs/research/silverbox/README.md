# Silverbox und erzwungene Schwingungen

Die aktuelle Methodenreferenz ist der eigenständige englische **[technische
Bericht v2.1](technical-report-v2.1.md)** vom 14. Dezember 2026:
[PDF](technical-report-v2.1.pdf) ·
[vollständige Reproduktionsanleitung](reproduction-addendum-20261214.md) ·
[Anleitung als PDF](reproduction-addendum-20261214.pdf) ·
[Quellstände, Prüfergebnisse und Hashes](reproduction-audit-20261214/README.md).

Die Fassung beschreibt die bereits am 12. Dezember eingereichte lokale
Simulationsnachoptimierung und ergänzt den geprüften Abgleich mit dem aktuellen
Quellstand sowie Release 0.5.5. Die drei kubischen Testwerte bleiben unverändert
**0,225626 / 0,290589 / 0,239058 mV**. Sie sind lokal nach dem offiziellen
Protokoll reproduziert; die Kuratorenprüfung ist noch nicht abgeschlossen.
Die neuen Aufrufe verwenden den unveränderlichen geprüften
[Reproduktionsstand](https://github.com/carstenartur/Regelsuche/tree/c9b5a7d6ac9fade88b7dafa4bfe83357c9267adf).

Der **[ursprüngliche Bericht v1.0](https://doi.org/10.5281/zenodo.25021937)**
vom 9. Dezember bleibt für die erste Einreichung separat zitierbar:
[PDF](technical-report-v1.pdf) · [Markdown](technical-report-v1.md).
Dieser DOI bezeichnet v1, nicht die spätere Nachoptimierung. Die
[am 12. Dezember eingereichte Fassung v2.0](technical-report-v2.md) und ihr
[PDF](technical-report-v2.pdf) bleiben ebenfalls unverändert erhalten.
Die weiter unten beschriebenen synthetischen Resonanzversuche sind
eigenständige Experimente.

**KI-Herkunft:** Der [datierte Nachtrag vom 20. Dezember 2026](ai-provenance-addendum-20261220.md)
trennt Projekt-Offenlegung, nicht belegte Einzelherkunft, Programmausführung,
automatisierte Prüfung und unabhängige Begutachtung. Historische Berichte und
Ergebnisse bleiben unverändert.

## Bericht und Reproduktionsanleitung erzeugen

Vom Repository-Stamm mit Python, Pandoc, ReportLab, Matplotlib, Pillow und
PyYAML ausführen:

```bash
python docs/research/silverbox/render_v2_draft.py \
  --source docs/research/silverbox/technical-report-v2.1.md \
  --output docs/research/silverbox/technical-report-v2.1.pdf
python docs/research/silverbox/render_reproduction_addendum.py
```

Die [Dokumentprüfung](report-v2.1-qa.json) kontrolliert die unveränderten
26 finalen Koeffizienten und zwölf Testergebniswerte, die Shell-/Python-Syntax
und die gerenderten Seiten. Sie ersetzt keinen numerischen Qualifikationslauf;
dessen genaue Belege stehen im Auditverzeichnis.

## Separate Nachoptimierungsqualifikation

Die [Trainings-/Validierungsqualifikation vom 12. Dezember](refinement-20261212/README.md)
prüft die neue freie Simulationsnachoptimierung bei unveränderter Strukturwahl.
Sie reduziert den kubischen Validierungs-RMSE von 0,237721 auf 0,221227 mV.
Ein [getrennt eingefrorener Folgelauf](refinement-20261212/official-evaluation/README.md)
verbessert anschließend alle drei kubischen Testwerte auf **0,225626 / 0,290589 /
0,239058 mV**, darunter Arrow vollständig um **10,96 %**. Die lineare Kontrolle
verschlechtert dort den Fehler leicht. Die endgültige [Berichtsfassung v2](technical-report-v2.md)
beschreibt die eingefrorene Auswertung und bindet die veröffentlichten
Quellen. Der Bericht ist kein extern begutachteter Artikel; eine aktualisierte
Wettbewerbsannahme wird daraus nicht abgeleitet. Die folgenden historisch
eingereichten Werte und der veröffentlichte Bericht v1 bleiben unverändert.
[Bericht v2 als PDF](technical-report-v2.pdf) ·
[Eingereichte v2-Werte](submission-v2.md) ·
[Formularbestätigung vom 12. Dezember](submission-v2-receipt-20261212.md) ·
[Abschlussprüfung und Dateihashes](report-v2-final-qa.json).

Der [ursprüngliche Entwurf](technical-report-v2-draft.md), seine PDF-Datei und
die [damalige Dokumentprüfung](https://github.com/carstenartur/Regelsuche/blob/fd37516cc582c3e89b8ca519ba023bf8f1d61333/docs/research/silverbox/report-v2-qa.json)
bleiben erhalten. Die historische Prüfung bindet den Renderer an diesen
damaligen Quellstand. Der um optionale Metadaten erweiterte Renderer erzeugt
den ursprünglichen Entwurf weiterhin bytegleich. Die Abschlussprüfung
kontrolliert alle 26 Koeffizienten, zwölf Ergebniswerte und neun PDF-Seiten;
sie führt keine erneute Modellanpassung oder Testauswertung durch.

Die endgültige Fassung wird vom Repository-Stamm mit demselben Renderer erzeugt:

```bash
python docs/research/silverbox/render_v2_draft.py \
  --source docs/research/silverbox/technical-report-v2.md \
  --output docs/research/silverbox/technical-report-v2.pdf
```

Ohne diese beiden Optionen bleibt die ursprüngliche Entwurfsfassung das Ziel.

## Gemessene Schaltung

Das Discovery-SDK erreicht im vollständigen Arrow-Test **0,326365 mV RMSE**
bei freier Simulation. Die Quelle ist die reale elektrische Schaltung von
Wigren und Schoukens. Der einzige Datensatz für Anpassung und Modellwahl
umfasst die 65.062 offiziellen Trainingspunkte. Das vor den archivierten
Ergebnissen eingecheckte [Protokoll](protocol.md) fixiert Auswahlregel,
Parameterbudget, drei Testsegmente und 50 erlaubte Initialisierungswerte.

| Verfahren | Anzahl Koeffizienten | Trainingsvalidierung (mV) | Multisine (mV) | Arrow vollständig (mV) | Arrow ohne Extrapolation (mV) |
|---|---:|---:|---:|---:|---:|
| Linear, gleiche Daten und Auswahlregel | 6 | 6,167801 | 6,973351 | 14,389203 | 6,630419 |
| Polynomiale Rückkopplung, automatisch gewählte Form | 20 | 0,237721 | 0,246541 | **0,326365** | 0,251528 |

Das Modell nutzt neun Eingangsspannungen, darunter den gegenwärtigen Wert,
sowie lineare, quadratische und kubische Terme der letzten drei *simulierten*
Ausgangsspannungen. Zur linken Seite kommt ein kubischer Term des aktuellen
Ausgangs. Sein nichtnegativer Koeffizient stellt die Eindeutigkeit sicher.
Die Funktion wird unabhängig aus dem Trainingspräfix per QR angepasst.
Die bekannte Physik der Schaltung motivierte den Kandidatenraum. Keine
Testantwort nach dem erlaubten Präfix erreicht das Modell. Die Tabelle
enthält einen Versuch auf einer bereits öffentlich bekannten Schaltung.
Ein universeller Modell- oder Geschwindigkeitssieg wäre damit unbelegt.

Die Vergleichsarbeit nennt für Arrow vollständig 1,41 mV (polynomiales
NARX), 0,772 mV (GP-NARX) und 0,26 mV (spezialisierter polynomialer
Zustandsraumansatz). Getestet wurden lokal der lineare und der
polynomiale SDK-Arm. Die drei Literaturwerte stammen aus den Tabellen 6 und
9. Eine unabhängige SVD-Anpassung mit analytischer kubischer Inversion
reproduziert alle sechs lokalen Testfehler innerhalb von 0,000000000013 mV.
Die [Koeffizienten und Rohwerte](official.tsv) beziehen sich auf Volt.

[Benchmark und Originaldaten](https://www.nonlinearbenchmark.org/benchmarks/silverbox) ·
[Originaler Split und Testauswerter](https://github.com/MaartenSchoukens/nonlinear_benchmarks/tree/f9fb3883086870a27b31917ccde1f78c95d53cb2) ·
[Vergleichswerte](https://doi.org/10.1017/dce.2026.10067)

Die [Unterlagen für das Ergebnisformular](submission.md) enthalten die englische Methodenbeschreibung und einen Lauf, der die Java-Modelle neu anpasst und die drei Fehlermaße mit dem Python-Paket des Veranstalters berechnet.

## Simulierter Resonanzversuch

Ein eigener Versuch prüft Hysterese, harmonische Projektion und aktive
Messplanung. Die Silverbox-Aufnahmen bleiben dabei außen vor. SciPy-DOP853
integriert einen Oszillator mit Dämpfung 0,07, linearer Steifigkeit 1,05,
kubischer Steifigkeit 1,2 und Eingangsfaktor 1. Jede Frequenzstufe erhält
40 Perioden. Die letzte Periode enthält 64 Abtastungen. Die Anregung wird
beim Frequenzwechsel phasengleich fortgesetzt; der Endzustand einer Stufe
initialisiert die nächste. Zwei Anregungsstärken (0,12 und 0,30) bilden die
Trainingsmenge. Vier vollständige auf- und absteigende Durchläufe bei zwei
anderen Stärken (0,18 und 0,22) bleiben für die Auswertung reserviert.

Die Java-Suche projiziert Anregung, Auslenkung und deren Kubus auf die
komplexen Fourierkomponenten. Erstes und drittes Harmonisches werden direkt
an den bekannten Anregungsfrequenzen berechnet. Die erste Projektion des
Kubus enthält die Wechselwirkung mit den gemessenen Oberwellen. Amplituden
und Phasen ergeben sich bei der Vorhersage aus einer RK4-Integration mit
128 Punkten pro Periode. Die 92 Teststufen verwenden ausschließlich Anregung,
frühere simulierte Zustände und den bekannten Ruhezustand am Versuchsbeginn.

| Suchraum | Amplituden-RMSE | Phasen-RMSE (rad) | Größter benachbarter Amplitudensprung am richtigen Gitterübergang |
|---|---:|---:|---:|
| Lineare Dynamik, Grundton | 0,590720 | 1,018801 | 0/4 |
| Kubische Dynamik, Grundton | 0,00005356 | 0,00003417 | 4/4 |
| Kubische Dynamik, Grundton plus dritte Harmonische | 0,00006443 | 0,00003477 | 4/4 |

Die beiden ausgeprägten Sprünge auf den absteigenden Durchläufen liegen bei
1,25000 bzw. 1,28909 rad je Zeiteinheit. Die aufsteigenden Durchläufe zeigen
im gewählten Frequenzbereich lediglich kleinere benachbarte Änderungen.
Beide kubischen Modelle finden die ausgeprägten Sprünge. Die zusätzliche
dritte Harmonische bringt bei diesen rauschfreien Signalen keinen weiteren
Genauigkeitsgewinn. [Alle Einzelprognosen](sweeps.tsv) · [Alle Gesetze](laws.tsv)

Aus acht gleich langen Anregungen mit gleicher Frequenz, jeweils aus Ruhe,
wählt das SDK anschließend die Amplitude 0,10, bei der die beiden bereits
fixierten Modelle die größte Differenz vorhersagen. Die Referenzintegration
liefert 0,662509, gegenüber Prognosen von 0,163534 (linear) und 0,662533
(kubisch). Unter einer angenommenen absoluten Toleranz von 0,04
identifiziert diese eine Messung das kubische Modell. Bei Gleichverteilung
über das Menü wären vier der acht möglichen Einzelmessungen erfolgreich.
Der Versuch verwendet eine synthetische Quelle mit bekannter kubischer
Form und keine neu erhobene physische Messung. [Acht Gegenproben](active.tsv)

## Reproduktion

Java 25, Maven und Python mit NumPy/SciPy genügen. SNLS80mV.mat aus dem
offiziellen ZIP (SHA-256
`5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4`)
ist bytegleich mit dem dort ausgewiesenen
[Forschungsarchiv](https://github.com/liouvill/PgDMM/blob/98346df8b4dffb6dbb932745cac6fa6917d5d594/silverbox_pgdmm/SNLS80mV.mat).
Der Prüfer validiert die Herkunft und die konvertierten Messbytes. Aus dem
Repository-Stamm mit der MAT-Datei im aktuellen Verzeichnis ausführen.

```sh
out="$PWD/target/silverbox"
mkdir -p "$out"
python docs/research/silverbox/prepare.py SNLS80mV.mat "$out/samples.bin"
python docs/research/silverbox/sweeps.py "$out/drive-periods.tsv"
python docs/research/silverbox/sweeps.py --active "$out/active-periods.tsv"
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=SilverboxStudyTest,OscillatorStudyTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DsilverboxSamples="$out/samples.bin" -DsilverboxReport="$out/official.tsv" \
  -DoscillatorSweep="$out/drive-periods.tsv" -DoscillatorActive="$out/active-periods.tsv" \
  -DoscillatorReport="$out"
python docs/research/silverbox/replay.py SNLS80mV.mat "$out/official.tsv"
```

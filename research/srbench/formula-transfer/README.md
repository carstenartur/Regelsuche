# Historischer SRBench-Transfer der neuen Formelsuche

Stand: 10. Dezember 2026. Dieser Versuch prüft, ob die optionalen Profile
`translated` und `recovered` die bisherige Auswahl auf vier bereits verwendeten
CAVA/PMLB-Tabellen verbessern.

**Es gibt keinen gemessenen Transfergewinn:** Auf allen zwölf Aufteilungen
liefern `shared`, `translated` und `recovered` identische endgültige Formeln,
Vorhersagen und protokollierte innere CV-Fehler. Sämtliche 48 neuen Fits sind
gültig. Die zwölf Fits der historischen Kontrolle `robust/cv_regularized`
reproduzieren deren archivierte Vorhersagen exakt. Die vollständigen
[Einzelentscheidungen](decisions.csv) und [Zusammenfassung](summary.json)
bewahren auch dieses Nullresultat.

## Konfiguration und Informationsgrenze

Das [vor dem ersten Fit festgelegte Protokoll](protocol.md) verwendet vier
Tabellen und die Seeds 42, 137 und 2026. Eingabebytes, Feature-Reihenfolge sowie
alle Trainings- und Testzeilenindizes wurden gegen das alte
`surface-pysr90`-Manifest geprüft. Die vier Profile bekommen jeweils dieselbe
Auswahl `cv_regularized`: zwei Wiederholungen einer dreifachen Kreuzvalidierung
mit Seed 41871, gepooltem quadratischem Fehler und unveränderten Regeln für
Stabilität und regularisierte Modelle. Alle sechs inneren Fits und die
endgültige Neuanpassung teilen sich 90 Sekunden einschließlich Prozessstart.
Jeder Versuch verwendet eine logische CPU. Drei getrennte Aufträge dürfen
gleichzeitig auf den CPUs 5, 6 und 7 laufen.

| Profil | Suchraum gegenüber `shared` |
| --- | --- |
| `robust` | Zusätzliche robuste Anpassung; historische Kontrolle |
| `shared` | Bestehende Suche mit gemeinsam verwendeten Teilausdrücken |
| `translated` | Zusätzlich verschobene Wurzel- und Exponentialantworten |
| `recovered` | Zusätzlich abschließende rationale Koeffizientenrekonstruktion |

Die robuste Anpassung bildet einen eigenen Zweig; sie gehört nicht zum
`translated`- oder `recovered`-Profil. Die Hauptvergleiche sind deshalb
`translated` gegen `shared` sowie `recovered` gegen `translated` und `shared`.
Alle Profile verwenden dieselben vorbestehenden Suchgrenzen; die neuen Optionen
erweitern den Kandidatenraum innerhalb der gemeinsamen äußeren Zeitgrenze.

Der Fit-Prozess erhält nur anonyme Trainingsmerkmale, Trainingsziele,
Testmerkmale und Seed. Die Testziele bleiben beim übergeordneten Scorer.
Datensatznamen steuern keine Suchentscheidung. Ausfälle werden nicht ersetzt
oder neu gestartet. Es wurden keine Schwellen nach Sichtung der Ergebnisse
geändert.

Der damals lokal eingefrorene mathematische Stand ist
`c3867cc63e0114dc643b933ce56a92e79f26b8c5`, Git-Tree
`baa1cc3e04b405d9ab61f8916ade2ba6dd2ae3a6`.
[source-manifest.json](source-manifest.json) bindet 103 Java-Quelldateien an
SHA-256-Werte. Lokale Entwicklungscommits müssen auf einem späteren
Veröffentlichungsremote nicht existieren; die Quellenhashes identifizieren den
untersuchten Stand unabhängig davon. Die bereits gebauten Klassen dieses Stands wurden vor dem Lauf
in einen eigenen Laufzeitordner kopiert. Java: Temurin 25.0.5+8;
Python: 3.12.16. [manifest.json](manifest.json) enthält alle Datenhashes,
Aufteilungen, Python-Paketversionen, Archivhashes und die exakten Hashes von
Adapter, Runner, Worker, Audit und Formelparser.
Eine [vollständige Quellenüberlagerung](../../../docs/research/translated-responses/source-snapshot/README.md)
rekonstruiert den damaligen mathematischen Tree auf der öffentlichen Basis,
einschließlich aller 103 Manifestquellen. Sie erhält die historische Bindung auch
nach der späteren semantikerhaltenden CI-Extraktion.

Die Adapteränderung erlaubt die beiden bereits im SDK vorhandenen Profile.
Sie verallgemeinert die Prüfung der CV-Metadaten auf dieselbe Auswahl bei
weiteren Profilnamen. Mathematische Implementierung und Standard
`joint/parsimonious` bleiben unverändert.

## Ergebnisse auf den vier Tabellen

Die Werte sind jeweils Mediane der drei Aufteilungen. Die Spalten für
Regelsuche gelten für alle vier getesteten Profile, da ihre Vorhersagen je
Aufteilung identisch sind. Die historischen PySR-Werte sind wiederverwendete,
neu nachgerechnete Messwerte; PySR wurde in diesem Versuch nicht neu angepasst.

| Tabelle | Training / Test je Aufteilung | Regelsuche R² | Regelsuche MAE | Historisches PySR R² | Historisches PySR MAE |
| --- | ---: | ---: | ---: | ---: | ---: |
| `624_fri_c0_100_5` | 75 / 25 | 0,888046 | 0,230740 | 0,460055 | 0,543643 |
| `611_fri_c3_100_5` | 75 / 25 | 0,466604 | 0,626777 | 0,111371 | 0,621103 |
| `first_principles_ideal_gas` | 22 / 8 | 0,994061 | 0,076530 | 0,630906 | 0,734093 |
| `first_principles_supernovae_zg` | 182 / 61 | 0,588229 | 0,126413 | −0,141656* | 0,161081* |

\* Bei PySR sind nur zwei der drei Supernova-Aufteilungen gültig. Seed 137
bleibt als `invalid_predict` erhalten, weil die Formel auf Testmerkmalen einen
Nullnenner erzeugt. Die beiden Mediane in dieser Tabellenzeile verwenden
unterschiedliche Anzahlen gültiger Aufteilungen. Der paarweise Vergleich
unten berücksichtigt das ausdrücklich.

Über alle zwölf gültigen Regelsuche-Fits pro Profil beträgt der Median von
R² 0,878694 und der von MAE 0,145960. MAE hat die jeweilige Zieleinheit;
der Median über verschiedene Tabellen ist daher nur eine ergänzende
Beschreibung. Er ersetzt nicht die Einzelwerte je Tabelle.

| Kandidat gegen Referenz, gemessen an R² | Siege | Gleichstände | Niederlagen | Ungültige Paare |
| --- | ---: | ---: | ---: | ---: |
| `translated` gegen `shared` | 0 | 12 | 0 | 0 |
| `recovered` gegen `translated` | 0 | 12 | 0 | 0 |
| `recovered` gegen `shared` | 0 | 12 | 0 | 0 |
| `shared` gegen `robust` | 0 | 12 | 0 | 0 |
| `recovered` gegen historisches PySR | 8 | 0 | 3 | 1 |

Die vorab festgelegte Gleichstandstoleranz beträgt 10⁻⁹ in R². Zwischen den
neuen Profilen ist die Gleichheit stärker: Die gespeicherten endgültigen
Vorhersagevektoren, Formelzeichenketten und CV-Fehler sind jeweils exakt gleich.
Das Ergebnis beruht daher nicht auf einer großzügigen Toleranz.

Bei `shared`, `translated` und `recovered` gewinnt achtmal die bestehende
regularisierte quadratische Regression, zweimal `bounded`, einmal `best`
und einmal `relative`. Bei `robust` gewinnt dreimal `bounded` statt zweimal
`bounded` und einmal `best`; die endgültigen Vorhersagen bleiben auch dort
identisch. Die Zusatzsuche verbessert hier weder die ausgewählte symbolische
Formel noch die Konkurrenzfähigkeit gegenüber den regularisierten Modellen.
Diese Beobachtung beschreibt die ausgewählten Modelle und protokollierten
CV-Verfahren; sie beweist nicht, dass intern kein weiterer Kandidat entstand.

## Historischer Wettbewerbervergleich

Die zwölf PySR-Zeilen wurden nur nach Prüfung aller vier Dateihashes,
sämtlicher zwölf Aufteilungen, der Feature-Reihenfolge, der 90-Sekunden-Grenze
und der protokollierten Versionen wiederverwendet: PySR 1.5.9,
SymbolicRegression.jl 1.11.3 und Julia 1.10.10. Aus den gespeicherten
Vorhersagen wurden R² und MAE erneut berechnet. Der historische Lauf verwendet
eine deterministische, serielle Suche mit höchstens 12.000 Auswertungen,
vier Populationen mit je 32 Individuen und maximaler Formelgröße 30;
die Operatoren und übrigen Einstellungen stehen im
[Worker](../benchmark_worker.py).

Auf den elf beidseitig gültigen Paaren liegen die R²-Mediane bei
0,888046 für Regelsuche und 0,460055 für PySR. Die Bilanz von acht Siegen,
drei Niederlagen und einem ungültigen Paar ist **die bereits bekannte
historische Bilanz**, kein zusätzlicher Gewinn der neuen Formelsuche.
Alle zwölf historischen Regelsuche-Kontrollen wurden exakt reproduziert:
Status, Auswahl, R², MAE und jeder einzelne Vorhersagewert stimmen überein.
Ein aktueller Zeitvergleich mit PySR wurde nicht ausgeführt.

## Kosten und Fehler

| Profil | Gültige Fits | Summe der äußeren Wandzeiten | Median je Fit |
| --- | ---: | ---: | ---: |
| `robust` | 12 / 12 | 80,002 s | 7,121 s |
| `shared` | 12 / 12 | 81,110 s | 7,164 s |
| `translated` | 12 / 12 | 87,384 s | 8,042 s |
| `recovered` | 12 / 12 | 84,669 s | 7,237 s |

Die Summe der 48 Wandzeiten beträgt 333,164 Sekunden; der längste Fit dauert
11,341 Sekunden. Die aufsummierten Zeitgrenzen betragen 4.320 Sekunden.
Bei drei parallel laufenden Aufträgen ist die Summe der einzelnen Wandzeiten
keine Gesamtdauer und keine CPU-Zeit. Die Schwankung zwischen den Profilen
erlaubt keine belastbare Aussage über kleine Laufzeitunterschiede.

Es gab keine Timeouts, fehlerhaften endgültigen Vorhersagen oder gescheiterten
Prüfungen der CV-Auswahl und regularisierten Alternativen in den 48 neuen Fits.
Die gesondert diskutierte Auditkorrektur für ungültige, nicht ausgewählte
Neuanpassungen ist in diesem Quellstand nicht enthalten; der Fehler trat hier
nicht auf. Die ursprüngliche PySR-Zeile mit `invalid_predict` bleibt im Archiv.

## Grenzen und Folgerung

Die vier Tabellen waren bereits in früheren Projektentscheidungen sichtbar.
Der Versuch ist deshalb ein eingefrorener historischer Transfertest. Drei
zufällige Aufteilungen derselben Tabelle sind keine drei unabhängigen
Datensätze. Ideal Gas ist ein kleines Beispiel aus dem Umfeld der
PySR-Veröffentlichung; die Supernova-Aufgabe prüft zufällige Interpolation
innerhalb desselben Datensatzes. Weder ein vollständiger SRBench-Durchlauf
noch ein neuer offizieller Wettbewerbsrang wurde gemessen.

Das starke Ergebnis der gezielten
[Offset-Kontrollen](../../../docs/research/translated-responses/README.md)
überträgt sich hier nicht auf bessere Vorhersagen. Die
[Koeffizientenrekonstruktion](../../../docs/research/symbolic-coefficients/README.md)
bringt auf diesen Tabellen ebenfalls keinen zusätzlichen Nutzen. Beide
Erweiterungen bleiben optional. Ein größerer Vergleich auf bisher ungenutzten
Funktionsfamilien und Tabellen muss den allgemeinen Nutzen erst zeigen;
weitere Anpassungen an diese zwölf Aufteilungen wären dafür ungeeignet.

## Belege und Reproduktion

[`runs.jsonl.gz`](runs.jsonl.gz) enthält alle 48 neuen Zeilen einschließlich
Formeln, Vorhersagen, CV-Verlusten, Verwerfungen und Alternativen.
[`reused-pysr.jsonl.gz`](reused-pysr.jsonl.gz) enthält alle zwölf ausdrücklich
als wiederverwendet markierten Wettbewerberzeilen.
[`historical-manifest.json.gz`](historical-manifest.json.gz) und
[`historical-runs.jsonl.gz`](historical-runs.jsonl.gz) bewahren das vollständige
alte 24-Zeilen-Archiv. [`SHA256SUMS.json`](SHA256SUMS.json) bindet diese
Dateien sowie Manifeste und Ergebnisübersichten an ihre Prüfsummen.

Die Aggregation lässt sich ohne Java oder erneute Fits ausführen. Im
Repository-Stamm mit Python 3.12 starten:

```bash
python - <<'PY'
import gzip
import hashlib
import json
from pathlib import Path
src = Path('research/srbench/formula-transfer')
for name, expected in json.loads((src / 'SHA256SUMS.json').read_text()).items():
    assert hashlib.sha256((src / name).read_bytes()).hexdigest() == expected, name
out = Path('target/formula-transfer-audit')
old = out / 'historical'
old.mkdir(parents=True, exist_ok=True)
for name in ('runs.jsonl', 'reused-pysr.jsonl'):
    (out / name).write_bytes(gzip.decompress((src / (name + '.gz')).read_bytes()))
(out / 'manifest.json').write_bytes((src / 'manifest.json').read_bytes())
for name in ('manifest.json', 'runs.jsonl'):
    (old / name).write_bytes(gzip.decompress((src / ('historical-' + name + '.gz')).read_bytes()))
PY
python research/srbench/formula-transfer/analyze.py \
  target/formula-transfer-audit target/formula-transfer-audit/historical
```

Ein neuer Fit benötigt die in [requirements.txt](../requirements.txt)
festgelegte Umgebung, den Java-25-Build des genannten mathematischen Stands,
die Änderungen der zwei lokalen Adapterkompatibilitäts-Commits `48936b5` und
`4f05793` sowie die
vier Dateien mit den im Manifest genannten Hashes. Im Checkout ausführen:

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am -DskipTests test-compile
mkdir -p target/formula-transfer-python
cp scripts/erbench/equations.py target/formula-transfer-python/regelsuche_srbench_equations.py
export REGELSUCHE_CLASSPATH="$(python -c 'from pathlib import Path; print(":".join(str(p.resolve()) for p in sorted(Path(".").glob("*/target/classes"))))')"
export PYTHONPATH="$PWD/research/srbench/experiment:$PWD/target/formula-transfer-python"
SRBENCH_OFFLINE=1 python research/srbench/formula-transfer/run.py \
  target/formula-transfer-audit/historical /pfad/zu/geprueften-eingaben \
  target/formula-transfer-neulauf --cpus 5 6 7
python research/srbench/formula-transfer/analyze.py \
  target/formula-transfer-neulauf target/formula-transfer-audit/historical
```

Die CPU-Liste muss in der verfügbaren Affinität liegen. Ein Neulauf mit einer
anderen CPU-Liste bleibt eine neue Messung. Der Runner prüft Eingaben,
historische Vorhersagemetriken und exakte Aufteilungen vor dem ersten Fit;
die drei Journaldateien bleiben auch bei einem späteren Abbruch erhalten.
Der Ergebnisordner darf vorher nicht existieren.

Die Adapter-, Vergleichs- und Audit-Suites bestehen zusammen **59 Tests**,
einschließlich echter Java-Aufrufe für beide neuen Profile und der
CV-Metadatenprüfung für vier Profile. Die Aggregation wurde aus den gepackten
Artefakten ohne erneute Suche reproduziert.

Nach der gemeinsamen Integration mit Formelsuche und ERBench-Qualifikation
wurden diese 59 Tests erneut mit den frisch gebauten Klassen des gemeinsamen
Arbeitsbaums bestanden. Der damalige gezielte Maven-Lauf bestand zusätzlich
25 Tests im mathematischen Kern und in der SDK-Kommandozeile. Vor der späteren
CI-Extraktion stimmten alle 103 Quellenhashes mit dem eingefrorenen Manifest
überein; das Quellenarchiv bewahrt und bestätigt diesen vollständigen Stand.
Die acht Evidenzprüfsummen bleiben unverändert. Die gesonderte
[CI-Nachprüfung](../../../docs/research/translated-responses/source-snapshot/README.md#semantikerhaltende-ci-korrektur)
bestätigt 31 gezielte Java-Tests und 482 bytegleiche native Wiederholungen ohne
neue Anpassung. Beide Integrationsprüfungen enthalten keinen neuen Benchmarklauf.

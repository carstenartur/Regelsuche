# Sichtbare Wolkenform als Prädiktor eines zusätzlichen Beschleunigungsfelds

Das bisherige effektive Feld um den beweglichen Schwerpunkt des sichtbaren Hintergrunds sagte die Sondenbahnen genauer voraus als die getestete Ergänzung um die Form der Punktwolke. Bei denselben fünf gekauften Trajektorien pro Anpassung wurde der Fehler in **63 von 64** gepaarten Testauswertungen größer. Auf den zwei vorab festgelegten neuen Starts verlor die zusätzliche Geometrie beide bisher bestandenen Tests. Die Standardauswahl verwendet weiter das radiale Feld. [Vorabprotokoll](../cloud-field-protocol.md)

| Starts | Kaufstrategie | Bahnen | Bisher unter 0,1 | Mit Wolkenform unter 0,1 | Median bisher | Median mit Wolkenform |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Sechs historische | Aktiv | 24 | 1 | 1 | 0,260721 | 0,396645 |
| Sechs historische | Gleichverteilt | 24 | 1 | 1 | 0,261562 | 0,398443 |
| Zwei neue | Aktiv | 8 | 1 | 0 | 0,230092 | 0,316200 |
| Zwei neue | Gleichverteilt | 8 | 1 | 0 | 0,241303 | 0,344291 |
| Alle | Beide | 64 | 4 | 2 | 0,255758 | 0,389578 |

Beide verlorenen Treffer betreffen die zweite fremde Bahn zum Seed 43391. Nach aktiven Käufen stieg ihr zentrierter normierter quadratischer Fehler von 0,082037 auf 0,133068, nach gleichverteilten Käufen von 0,079734 auf 0,115318. Jeder Seed verwendet vier neue Anfangsbedingungen. Beide Kaufstrategien werden auf diesen gleichen vier Bedingungen geprüft. Die 64 Bewertungen umfassen daher 32 verschiedene externe Anfangsbedingungen. [Alle Einzelwerte](trajectories.tsv)

## Allgemeine Lernhypothese und Messaufwand

In dieser Topologie beeinflusst ein sichtbarer Hintergrund die neutralen Sonden. Das ursprüngliche Modell kombiniert ein radiales Paarfeld mit einem radialen Zusatzfeld um den augenblicklichen Hintergrundschwerpunkt. Bei der Alternative krümmt die regularisierte inverse Kovarianz der sichtbaren Positionen dieses Zusatzfeld in die Hauptachsen der Punktwolke. Die Form wird im Rollout ausschließlich aus den jeweils vorhergesagten sichtbaren Positionen berechnet. Im Lerner kommen weder Simulatorquellkräfte noch Weltnamen oder versteckte Teilchen vor. Die Alternative liegt im Forschungsskript `cloud_field_study.py` und ist dort über `fit_cloud_field(tape)` prüfbar. Eine isotrope sichtbare Wolke erzeugt exakt das bisherige Feld. Das Paarfeld und die Zahl der anzupassenden Amplituden sind in beiden Armen gleich.

Sechs alte und zwei neue Starts mit je zwei Kaufstrategien ergaben 16 Messbänder. Jedes Band enthält die Anfragen und Antworten aus fünf tatsächlich bezahlten Versuchen mit Rauschstärke 0,002, insgesamt 80 Käufe über die 16 Läufe. Beide Arme wurden auf genau demselben Messband angepasst. Pro Arm und Band wurden 84 Kandidaten mit derselben Zahl von Regressionen und derselben Integrationsschrittregel bewertet. Die Alternative benötigt zusätzlich eine 2×2-Matrixrechnung je beobachteter oder fortgeschriebener Hintergrundkonfiguration. Der Versuch gleicht Käufe, Kandidaten und Regressionsläufe an. Wandlaufzeiten und Gleitkommaoperationen wurden nicht gleichgesetzt.

Erst nach der Anpassung beider Modelle ruft die Auswertung die vier externen, rauschfreien Bahnen ab. Für beide Arme verwendet sie dieselben gemessenen Referenzpositionen. Alle ursprünglichen 64 Fehler wurden bis zur absoluten oder relativen Toleranz von `1e-12` reproduziert. Die Prüfsummen umfassen pro Lauf ausschließlich die fünf erworbenen Anfragen und Antworten. [Messband-Prüfsummen und Anpassungen](fits.tsv)

Die Untersuchung betrifft die eine öffentliche Mehrsondenwelt mit neutralen Sonden (`dark_matter`). Bei den historischen Fällen blieb die Zahl bestandener Bahnen stabil, obwohl die Fehler bei 47 von 48 Bewertungen stiegen. Die sichtbare Anisotropie taugt in diesem Versuch nicht als Ersatz für belastbare Positionsinformationen über zusätzliche Quellen. Die Ergebnisse rechtfertigen keine Umstellung der bisherigen Suchstrategie. [DiscoverPhysics-Datenquelle](https://github.com/SampsonML/DiscoverPhysics/tree/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5)

## Reproduktion

Zur externen Software gehören NumPy, SciPy und die im früheren Versuchsbericht angegebenen Simulator-Abhängigkeiten. `DP` bezeichnet den gepinnten DiscoverPhysics-Checkout. Die Schalter für vorzeitige Bestätigung bleiben im Festbudgetversuch ungesetzt. Die folgende Ausführung erzeugt die fünf Messkäufe je Seed und Strategie, passt beide Geometrien an und überprüft die Basisauswertung gegen den ursprünglichen Lauf.

```bash
export PYTHONPATH="$DP/ScienceAgent:$DP/PhysicsSchool"
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1
python scripts/discover_physics/run.py --world dark_matter --seeds 2141 9029 47623 73147 38851 62497 43391 88801 \
    --budget 5 --noise .002 --output target/cloud-field-data
python scripts/discover_physics/cloud_field_study.py --tapes target/cloud-field-data --output target/cloud-field-result
cmp target/cloud-field-result/trajectories.tsv docs/research/active-equation-experiments/cloud-field/trajectories.tsv
cmp target/cloud-field-result/fits.tsv docs/research/active-equation-experiments/cloud-field/fits.tsv
python -m unittest discover -s scripts/discover_physics -p 'test_*.py'
```
## Wiederverwendung im regulären Fitter

Die Suchfamilie und ihre Validierung bleiben gleich. Der reguläre Fitter leitet die gemessenen Beschleunigungen und die positionsabhängigen Abstände je bezahlter Trajektorie einmal ab. Vorher wiederholte er dies für jede der 28 Exponent-Länge-Kombinationen. Die achsenweisen Abstände und Richtungen bleiben bis zum Ende dieses Fits im Speicher. Für die typischen fünf Trajektorien mit jeweils zehn Zeitpunkten, 20 Hintergrundteilchen und fünf Sonden benötigen allein die paarweisen relativen Positionen und quadrierten Abstände rund 0,60 MB zusätzlich. Der dynamische Integrator berechnet Felder an jeder neuen vorhergesagten Position weiterhin neu.

Für jede der 84 Feldkombinationen summiert der Fitter die Normalgleichungen der fünf Trainingstrajektorien einmal. Jede ausgelassene Trajektorie wird durch Subtraktion ihres Beitrags berücksichtigt, der Gesamtfit verwendet dieselben Summen. Die Zahl solcher achsenweisen Summen pro Fünferband sinkt von 1.008 auf 168. Datensätze, Reihenfolge der Additionen bei jeder Summe, Strukturprüfung und Koeffizientenanpassung sind erhalten.

Der Vergleich mit dem ursprünglichen Commit prüft alle Rangpositionen auf den Kaufpräfixen der Länge zwei, drei, vier und fünf. Der Hash umfasst pro Kandidat die exponentiellen Feldparameter, angepassten Koeffizienten und Kreuzvalidierungsfehler in exakter Hexadezimaldarstellung sowie den vollständigen exportierten Python-Quelltext. Für den Laufzeitvergleich folgen pro Band vier abwechselnd angeordnete Vorher/Nachher-Durchgänge nach der Prüfung der Ranglisten; die Zeitmessung umfasst nur den vollständigen Fit der fünf gekauften Trajektorien. `OPENBLAS_NUM_THREADS=1` und `OMP_NUM_THREADS=1` gelten für beide Arme.

```bash
git show d76df2095ec54badd45421be451a57ec9fc9ec58:scripts/discover_physics/probe_search.py > target/probe_search_original.py
python scripts/discover_physics/benchmark_probe_fit.py --baseline target/probe_search_original.py \
    --tapes target/cloud-field-data --output target/cloud-field-fit-time
cmp target/cloud-field-fit-time/fit-ranking.tsv docs/research/active-equation-experiments/cloud-field/fit-ranking.tsv
```

Auf allen 16 Bändern stimmten die 84 Kandidaten bei jedem der vier Kaufpräfixe bis zum letzten Bit und in derselben Reihenfolge überein. Das umfasst 5.376 Rangpositionen. Der Median der 16 bandweisen Wandzeiten sank von 188,48 auf 78,46 ms, der Median der Prozess-CPU-Zeiten von 121,54 auf 64,22 ms. Bei 13 von 16 Bändern war die neue Implementierung in beiden Zeitmaßen schneller. Die Messung lief auf einem geteilten Rechner. Besonders beim aktiven Band 73147 dauerte ein Fit im Median 3,05 s vor und 5,19 s nach der Änderung. Über alle 16 Bandmediane summiert war die Wandzeit dadurch um 22,5 % höher, die CPU-Zeit dagegen um 19,8 % niedriger. Die Zahlen beschreiben die beobachtete Verteilung. [Alle 64 geprüften Ranglisten](fit-ranking.tsv) · [Einzelne Zeitmessungen je Band](fit-timing.tsv)

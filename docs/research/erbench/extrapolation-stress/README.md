# Schutz vor extremen Extrapolationsfehlern bei ERBench

Ein Stressversuch allein aus Trainingsdaten markierte neun der 192 öffentlich generierten Formeln als riskant. Wählte man in diesen Fällen den Trainingsmedian als Ersatz, sank der externe skalierte RMSE in allen neun Fällen. Die Zahl der Fälle über der vorab festgelegten Fehlerschwelle halbierte sich in beiden getrennten Versuchen. Zwei nichtendliche Vorhersagen und ein endlicher Fehler von 2,76 × 10¹⁹⁹ bleiben bestehen. Die Ergebnisse begründen einen experimentellen Einsatz als Warnsignal. Für eine automatische Standardauswahl ist der Nutzen außerhalb dieser beiden Stichproben offen.

| Messgröße | Erstversuch, 32 Familien / 64 Ziehungen | Wiederholung, 64 andere Familien / 128 Ziehungen |
|---|---:|---:|
| Markierte Ziehungen / betroffene Familien | 6 / 5 | 3 / 2 |
| Skalierter RMSE verbessert / verschlechtert / unverändert | 6 / 0 / 58 | 3 / 0 / 125 |
| Mindestens ein nichtendlicher Testwert, Original → mit Ersatz | 4 → 0 | 4 → 2 |
| Skalierter RMSE > 10⁶, einschließlich nichtendlicher Vorhersagen | 8 → 4 | 6 → 3 |
| Median des skalierten RMSE | 0,06253 → 0,06253 | 0,03475 → 0,03475 |
| Alle Testwerte innerhalb der numerischen Toleranz | 10 → 11 | 22 → 22 |
| Offizielle symbolische Recovery unter den geänderten Formeln | 0/6 → 0/6 | 0/3 → 0/3 |
| Ausgewertete externe Messpunkte | 9.472 | 20.288 |

Die zwei Ziehungen jeder Familie teilen die Formelstruktur. Das sind 96 verschiedene Familien und sieben betroffene Familien. Unveränderte Formeln behalten ihren Recovery-Wert bei. Der zusätzliche numerische Treffer `syneq_4202`, Seed 99173, liegt mit allen Zielwerten betragsmäßig unter 5,73 × 10⁻⁸. Der Median nahe null besteht die absolute Toleranz, obwohl die tatsächliche Formel eine andere ist. Ein konkreter Gewinn betrifft `syneq_664`, Seed 41871. Der skalierte externe RMSE sinkt von 6,89 × 10⁹⁷ auf 0,163. Bei `syneq_961` bleibt ein Fehler von 2,76 × 10¹⁹⁹ unerkannt. Das illustriert die Reichweite der gewählten Probe.

## Versuchsaufbau

Der Java-Solver `joint` erhält ausschließlich anonymisierte Trainingsmatrizen. Für jeden Versuch schreibt er vor der Gegenprüfung alle Formeln einschließlich SHA-256 der Eingabe. Benchmarkquelle und feste Familienreihenfolge entsprechen dem Projektadapter. In der nach Strukturhash sortierten Holdout-Menge verwendet der Erstversuch die nullbasierten Positionen 500 bis 531 und die Wiederholung 800 bis 863, mit beiden Standardseeds 41871 und 99173. Die Reihenfolge und der Generator sind im [Versuchsprotokoll](protocol.txt) und im [Wiederholungsprotokoll](replication.txt) festgelegt. Beide wurden vor Erzeugung des jeweiligen Panels lokal gesetzt. Der Quellstand für diese Dokumente wurde im Anschluss zusammengestellt.

Je Eingangsspalte erweitert der Prüfcode den zwischen Trainingsminimum und -maximum beobachteten Bereich an beiden Seiten um eine halbe Spannweite. Geprüft werden 1.024 deterministische, unverschobene Halton-Punkte aus diesem Quader. Für die beobachteten Antworten sind `m` der Median und `s = max(10⁻¹², max |y − m|)` die Skala. Sobald mindestens 1 % der Proben nicht endlich sind oder mindestens eine endliche Vorhersage mehr als `10⁶ s` von `m` abweicht, wird `m` als konstante Ersatzformel gewählt. `audit.py freeze` erhält ausschließlich Trainingsmatrizen und fertige Formeln. Das gesonderte `score` liest anschließend externe Antworten und die eingefrorenen Entscheidungen. Der Median ist eine Diagnosebasis, keine vermutete wissenschaftliche Gesetzmäßigkeit.

Der skalierte RMSE je Ziehung ist `sqrt(mean(((Vorhersage − Referenz) / s)²))` über alle externen Zeilen. Eine einzige nichtendliche Vorhersage setzt den Wert auf unendlich. Der numerische Treffer erfordert `|Vorhersage − Referenz| ≤ 10⁻⁶ + 10⁻⁶ |Referenz|` für jede Zeile. Dies ist ein projektspezifisches Testmaß. Der offizielle Recovery-Auswerter prüft zusätzlich die neun geänderten Formelpaare auf symbolische Übereinstimmung gemäß der Veranstalterdefinition. Die beiden öffentlichen Panels sind eigenständige Versuche. Eine neue offizielle Wettbewerbswertung wurde dafür nicht ausgeführt.

Die Modelle und Laufzeiten stehen in `models.tsv` und `transfer-models.tsv`, die vor der Auswertung eingefrorenen Entscheidungen in `decisions.tsv` und `transfer-decisions.tsv`, alle numerischen Ergebnisse in `scores.tsv` und `transfer-scores.tsv`, die offiziellen Paarprüfungen in `recovery.tsv` und `transfer-recovery.tsv`. Die langen Familienhashes in den Ergebnistabellen identifizieren die getrennten Strukturen. Die Teilnehmerdaten des privaten Wettbewerbs sind für diesen Lauf weder erforderlich noch enthalten.

## Reproduktion

Voraussetzungen sind Linux, Git, Java 25, Maven 3.9.9 oder höher und Python mit NumPy, SciPy, pandas, scikit-learn, SymPy, tqdm und zss. Der Versuch verwendete Temurin 25.0.5, Python 3.12.16, NumPy 2.3.5, SciPy 1.17.0, scikit-learn 1.8.0, pandas 2.2.3 und SymPy 1.14.0. Im folgenden Beispiel liegt der entpackte Versuchsordner im aktuellen Arbeitsverzeichnis. Die generierten Daten bleiben außerhalb der Quellverzeichnisse.

```bash
study="$PWD/docs/research/erbench/extrapolation-stress"
out=$(mktemp -d)
git clone https://github.com/carstenartur/Regelsuche.git "$out/regelsuche"
git -C "$out/regelsuche" checkout b5b450ace959abe4892fc4694d846d8ddae694df
git clone https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark "$out/source"
git -C "$out/source" checkout 95bf15c27de68c3f170ca6140d2e4a811c60344f
(cd "$out/regelsuche" && mvn -B -ntp -pl regelsuche-discovery-sdk -am test-compile)
python "$study/reproduce.py" "$out/regelsuche" "$out/source" "$out/results"
```

Der Java-Aufruf ist wie im eingefrorenen Wettbewerb auf einen logischen CPU-Kern, maximal 768 MiB Heap und 45 Sekunden pro Aufgabe begrenzt. Ein eigener Warm-up-Fit geht jedem Panel voraus. `fit_seconds` ist die mit monotoner Uhr gemessene Zeit zwischen Absenden der einzelnen Matrix an den warmen Java-Prozess und Eingang der Formel, einschließlich anschließender Ergebnisaufbereitung und SHA-256-Berechnung vor dem Zeitstempel. Sie enthält weder Java-Start/Warm-up noch Stressprüfung, Datenaufbereitung und externe Bewertung. Die Medianzeiten pro Fit waren 0,121 s und 0,114 s. Die Gesamtsummen waren 9,63 s und 18,83 s zuzüglich 1,25 s und 0,93 s Start/Warm-up. Die Messung belegt keinen Laufzeitvorteil der neuen Auswahl. Bei allen 192 Fits wurde das Zeitlimit eingehalten.

[Öffentlicher ERBench-Generator](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) · [Regelsuche-Solverstand](https://github.com/carstenartur/Regelsuche/tree/b5b450ace959abe4892fc4694d846d8ddae694df) · [Offizieller Blindtest des unveränderten Solvers](https://github.com/carstenartur/Regelsuche/pull/1532)

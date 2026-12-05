# Wurzel und Quadrat einer additiven Formel als zusätzliche Hypothesen

Bei `matsci11` aus LLM-SRBench soll die mechanische Spannung aus Dehnung und Temperatur vorhergesagt werden. Die Standardauswahl verfehlt im Hauptlauf an mindestens einem inneren Testpunkt den Zielwert um 44,02 %. Eine zusätzliche Modellfamilie senkt diesen größten Fehler auf 8,65 %. Auf den äußeren Testpunkten sinkt er von 0,50 % auf 0,044 %. Damit besteht die Zusatzsuche in zwei von vier Trainingsziehungen beide Testbereiche. Die Standardauswahl besteht für diese Aufgabe in keiner Ziehung beide Bereiche. Die gewonnene Formel ist eine numerische Näherung. Ihre additive Struktur unter der Wurzel weicht von der im Benchmark hinterlegten Materialgleichung ab.

## Modellfamilien und Auswahl

Wenn die Zielwerte im Anpassungsteil durchgängig dasselbe Vorzeichen haben, darf die Suche zwei weitere Familien vorschlagen. Eine Null ist bei beiden Vorzeichen zulässig. Bei gemischtem Vorzeichen oder ausschließlich Nullen entstehen keine zusätzlichen Kandidaten.

- Für die erste Familie passt der Kern eine additive Funktion an die quadrierten Zielwerte an. Auf der ursprünglichen Skala sagt er die Quadratwurzel dieser Funktion mit dem im Anpassungsteil beobachteten Vorzeichen vorher. Ein negativer Radikand liefert eine undefinierte Vorhersage.
- Für die zweite Familie passt er eine additive Funktion an die Quadratwurzeln der Zielbeträge an. Die Vorhersage ergibt sich durch Quadrieren des Funktionswerts und Anwenden des beobachteten Vorzeichens. Echte Nullen bleiben erlaubt. Beim Quadrieren gilt eine nicht darstellbare Größe oder ein von einem Wert ungleich null auf null gerundetes Ergebnis als undefiniert.

Pro zulässiger Aufgabe kommen höchstens zwei zusätzliche additive Suchen hinzu. Anzahl und Schätzung der kontinuierlichen Parameter stammen aus der inneren Formel. Die zusätzlichen Operationen tragen zur Modellkomplexität bei. Alle Kandidaten werden auf den beiden zurückgehaltenen Trainingsmengen **in Einheiten der ursprünglichen Zielgröße** nach demselben Kriterium wie die Standardmodelle bewertet. Nach der Wahl der Formeln werden die Vorhersagen auf den unabhängigen Testpunkten ausgewertet. Für eine unter der Wurzel oder dem Quadrat gebundene Koeffizientenbeziehung liefert das SDK auch die entsprechend transformierte freie Ausgangsformel. Die [Messplanung](coefficient-measurements.md) vergleicht deren Vorhersagen in den ursprünglichen Zieleinheiten. Ein frischer SDK-Aufruf mit der Standardmethode liefert weiterhin den ursprünglichen Sieger. Die erweiterte Suche kann eine andere Formel wählen.

## Vier Trainingsziehungen auf 240 Aufgaben

Jede Zahl zählt Aufgaben, die an jedem verlangten externen Punkt innerhalb der Zehn-Prozent-Grenze liegen. Ein Zielwert null verlangt eine exakte Null. Bei 129 synthetischen Aufgaben müssen der innere und der äußere Testbereich bestehen. Bei 111 Transform-Aufgaben zählt der gelieferte Testbereich. Die vier Trainingsziehungen verwenden dieselben externen Testpunkte.

| Trainingsziehung | Standard | Mit Zusatzfamilien | Gewonnene Aufgaben | Verlorene Aufgaben |
|---|---:|---:|---|---|
| 41871 (Hauptlauf) | 128 | 128 | Material `matsci11` | Reaktion `crk22` |
| 121 | 121 | 120 | – | Reaktion `crk6` |
| 2025 | 125 | 126 | Material `matsci11` | – |
| 777 | 124 | 124 | Reaktion `crk15` | Reaktion `crk6` |

Bei `crk15` sinkt der größte äußere Fehler in Ziehung 777 von 11,43 % auf 1,55 %. Bei `crk22` steigt er im Hauptlauf von 9,41 % auf rund 890 %. Die interne Validierung kann also auch eine erheblich schlechter extrapolierende Formel bevorzugen. Für die 111 Transform-Aufgaben ändert sich die numerische Entscheidung in keiner der vier Ziehungen. Über alle Aufgaben und Ziehungen stehen drei Gewinnen drei Verluste gegenüber. Die getrennten Aufrufe erlauben Anwendungen, bei wissenschaftlich begründeter Vorzeichenannahme einen zweiten Kandidaten zur Prüfung heranzuziehen. [Ergebnisse je Ziehung und Bereich](scientific-equation-discovery/output-power-summary.tsv) · [Alle Änderungen auf den Testbereichen](scientific-equation-discovery/output-power-changes.tsv)

## Unabhängige Kontrollfunktionen

Vier vorab festgelegte Funktionen kombinieren zwei Eingangsgrößen, einen quadratischen oder linearen Term und eine Sinus- oder Kosinusfunktion. Für jede ausgegebene Wurzel bzw. jedes ausgegebene Quadrat gibt es ein positives und ein negatives Beispiel. Der Versuch verwendet 480 rauschfreie Trainingszeilen und 500 neue Prüfpunkte pro Funktion. Der größte relative Fehler liegt mit der Zusatzsuche zwischen 4,3 × 10⁻¹⁶ und 2,7 × 10⁻¹⁴. Der Standard erreicht auf denselben vier Beispielen zwischen 0,62 % und 6,35 %. Auf der vorzeichenwechselnden linearen Kontrollfunktion bleiben beide exakt. Diese Kontrollen messen die Fähigkeit, die vorgegebene Funktionsform zu treffen. [Formeln und Einzelwerte](scientific-equation-discovery/output-power-controls.tsv)

## Reproduktion

Mit Java 25 den [LLM-SRBench-Datenstand vorbereiten](scientific-equation-discovery.md#reproduktion). Für die drei weiteren Ziehungen die Datenaufbereitung mit `--seed 121`, `--seed 2025` beziehungsweise `--seed 777` und einem eigenen Ausgabeverzeichnis wiederholen.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ScientificOutputPowerBenchmarkTest -Dsurefire.failIfNoSpecifiedTests=false \
  -DscientificOutputPowerData="$PWD/target/llm-srbench-data:$PWD/target/llm-srbench-data-121:$PWD/target/llm-srbench-data-2025:$PWD/target/llm-srbench-data-777" \
  -DscientificEquationOutput="$PWD/target/scientific-output-powers"
```

Der Aufruf verwendet den Pfadtrenner des Betriebssystems. Unter Linux und macOS ist das ein Doppelpunkt. Für einen einzelnen Lauf genügt ein Datenverzeichnis.

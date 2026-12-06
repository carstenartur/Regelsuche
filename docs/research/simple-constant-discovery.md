# Einfache Parameter als konkurrierende Messgesetze

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

Eine frei geschätzte Potenz von 0,4999997 kann zu Messungen einer Quadratwurzel passen. Aus demselben Fit kann der mathematische Kern ein zweites Modell mit dem Exponenten 1/2 ableiten. Das Discovery-SDK bietet diese Prüfung über `withSimpleConstants()` an. Sie ist im breiten Suchprofil aktiv. Die Rangliste enthält weiterhin die frei angepasste Hypothese. `result.validatedSimpleConstants()` enthält die neue Formel, wenn sie sich auf beiden zurückgehaltenen Trainingsgruppen bewährt. Dann liefert auch `result.relativeErrorSelection()` diese Variante.

## Numerischer Vergleich und algebraische Identität

Bei einem kontrollierten Vergleich auf LLM-SRBench benutzen beide Profile dieselben anonymisierten Trainingszeilen und den gleichen Ausgangsbestand an Formeln. Im Profil `simple` kommt allein die diskrete Parameterhypothese hinzu. Alle 240 ausgewählten Modelle stehen vor der Auswertung der externen Testpunkte fest. Für jede der 111 Transform-Aufgaben untersucht der [algebraische Prüfer](transform-symbolic-comparison.md#was-der-symbolische-befund-bedeutet) die jeweils tatsächlich ausgegebene Formel. Bei proportionalen Formen ist der Quotient aus Referenz und Vorhersage eine von null verschiedene Konstante.

| Trainingsziehung | Exakte Identitäten vorher → nachher | Exakt oder proportional vorher → nachher | Gewählte Varianten auf Transform | Numerisch gelöste Aufgaben vorher → nachher (relative Auswahl) |
|---|---:|---:|---:|---:|
| 41871 | 5 → 25 | 20 → 38 | 29 | 187 → 187 |
| 121 | 6 → 22 | 23 → 38 | 30 | 184 → 184 |
| 2025 | 5 → 21 | 31 → 41 | 27 | 180 → 180 |
| 777 | 7 → 31 | 25 → 46 | 36 | 184 → 184 |

Alle 2.952 einzelnen numerischen Bestehensentscheidungen stimmen überein, über beide Auswahlverfahren, alle vier Ziehungen, jeweils 240 ID-Tests und 129 OOD-Tests. Beim Gesamtergebnis muss eine Aufgabe alle vorhandenen externen Bereiche bestehen. Die vier Ziehungen verwenden dieselben Gleichungen und externen Testpunkte. Die Parameterregel entstand aus der Analyse dieses bekannten Benchmarks. [Einzelwerte einschließlich beider Transform-Ausdrücke und algebraischer Befunde](simple-constant-discovery/results.tsv)

Beim Beispiel `i.10.7_1_0` enthält die ursprünglich gewählte Formel zwei zusätzliche Potenzfaktoren mit Exponenten von etwa 0,00000027 und −0,00000035. Der Vorfaktor liegt bei −0,99999975 und der Exponent am verbleibenden Radikanden bei 0,49999971. In der Hauptziehung wählt der erweiterte Kern so die kürzere Formel $-x_2\sqrt{1-(x_1/x_0)^2}$. Beide Versionen bestehen die numerische Prüfung. Für die zweite weist der algebraische Prüfer unter den beobachteten Vorzeichenannahmen die Identität mit der Referenz nach.

## Auswahl im mathematischen Kern

Die Suche geht vom Gewinner nach relativem Validierungsfehler aus. Sie prüft Parameter im Abstand von höchstens $10^{-6}$ zu ±1 und Potenzexponenten mit Betrag bis fünf im selben Abstand zu Brüchen mit Nennern eins bis vier. Potenzprodukte, Summen zweier Potenzprodukte, separierbare Modelle und gekoppelte rationale Modelle erzeugen ihre Varianten direkt aus den gefitteten Parametern. Damit bleiben beispielsweise die Polstellenprüfung des rationalen Auswerters und die Vorzeichenbehandlung des Potenzprodukts wirksam. Ausführbare `ScientificFormula`-Bäume ohne separate Signalmetadaten können die Regel auch direkt anwenden. Die Auswertung einer solchen neuen Hypothese benötigt keinen Compiler.

Im Inneren und am Rand des Trainingsbereichs vergleicht die Suche jeweils die größte relative Abweichung. Bei Ziel null muss eine endliche Vorhersage exakt null sein, damit der Fehler endlich ist. Für einen Ausgangsfehler $e$ darf die neue Formel pro Gruppe höchstens $e + \min(10^{-5},\max(e,64\,\mathrm{ulp}(1)))$ erreichen. Diese Grenze schützt auch einen sehr präzise gemessenen Koeffizienten in der Nähe von eins. Besteht die Variante, wird sie mit eigenen gemessenen Fehlern in die Rangliste aufgenommen. Eine Entscheidung für diese Formel beruht auf der Auflösung und dem Bereich der vorliegenden Messungen. Für Anwendungen mit höherer Genauigkeit oder einem anderen Wertebereich lassen sich beide Hypothesen auf neuen Daten vergleichen.

## Reproduktion mit Java 25

Die [Datenvorbereitung](scientific-equation-discovery.md#reproduktion) beschreibt den Download des fixierten Parquet-Exports. Der Lauf benötigt Maven sowie Python mit NumPy, PyArrow und SymPy. Die Verzeichnisse je Seed enthalten die eingefrorenen Ausdrücke, die getrennten Fehler für ID und OOD und die nachgelagerten algebraischen Befunde.

```bash
quelle="$PWD/target/llm-srbench-source"
for seed in 41871 121 2025 777; do
  daten="$PWD/target/scientific-data/$seed"
  python scripts/prepare-scientific-equation-benchmark.py --data-dir "$quelle" --out "$daten" --seed "$seed"
  for profil in baseline simple; do
    ziel="$PWD/target/simple-constant-study/$seed/$profil"
    mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificPairedComparisonTest \
      -Dsurefire.failIfNoSpecifiedTests=false -DscientificPairedProfile="$profil" \
      -DscientificPairedData="$daten" -DscientificPairedOutput="$ziel"
    python scripts/audit-scientific-comparison.py --source "$quelle" --draw "$daten" \
      --models "$ziel/java.tsv" --native-scores "$ziel/java-scores.tsv" --out "$ziel/certificates.tsv"
  done
done
```

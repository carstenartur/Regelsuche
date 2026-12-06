# Wie nahe kommt Regelsuche einer Lösung für jede Aufgabe?

Die Zahlen unten gehören zum beschriebenen Versuch. Den Vergleich des breiten Profils vom 6. Dezember mit der anschließenden zuschaltbaren Sucherweiterung enthält der [Bericht zur Koordinatensuche](composed-coordinate-laws.md).

Im festgelegten Hauptlauf findet Regelsuche für **142 von 240 Aufgaben** automatisch eine Formel, die die numerische Prüfung besteht. Für **150 Aufgaben** enthält die Ergebnisliste mindestens eine erfolgreiche Formel. Damit ergeben sich zwei unterschiedliche Entwicklungsaufgaben. In acht Fällen kann eine bessere Entscheidung zwischen vorhandenen Formeln genügen. Bei 90 Aufgaben muss die Suche eine besser passende Formel erzeugen.

## Versuch

Der Vergleich verwendet dieselben anonymen Messspalten, Trainingsziehungen, Lern- und Validierungsteilmengen sowie externen Prüfpunkte wie der [Versuch zur schrittweisen Vorwärtssuche](forward-equation-discovery.md). Die Java-Suche erhält ausschließlich numerische Trainingsdaten. Alle Entscheidungen beider Varianten und aller vier Ziehungen eines Vergleichs stehen fest, bevor der Prüfer die externen Zielwerte lädt. Für einen numerischen Treffer darf der relative Fehler an keinem Prüfpunkt über zehn Prozent liegen. Ein Zielwert null verlangt die Vorhersage null. Auf Synth muss **dieselbe Formel** die innere und die äußere Prüfung bestehen. Transform besitzt nur die innere Prüfung. Der verwendete veröffentlichte [Datenstand und seine Prüfsummen](scientific-equation-discovery.md#benchmarkprotokoll) enthalten 240 Aufgaben. Der [ICML-Artikel](https://proceedings.mlr.press/v267/shojaee25a.html) zählt 239. Numerische Treffer und algebraische Rekonstruktion sind verschiedene Messgrößen.

Die erste Erweiterung verfolgt bei gleichem Budget von zehn Gliedern und einer Anpassungs-NMSE von höchstens 10⁻¹² bis zu drei konkurrierende Termmengen auf derselben Tiefe. Die Suche bewertet Vorschläge nach der erwarteten Abnahme der Residuenquadratsumme auf den Anpassungsdaten, passt die Koeffizienten gemeinsam neu an und führt verschiedene Reihenfolgen derselben Termmenge zusammen. Der bisherige Einzelpfad steht weiterhin als Kandidat zur Verfügung.

Die zweite Erweiterung prüft zusätzlich die Formen $\exp(g)$, $-\exp(g)$, $\log(g)$ und $1/g$. Die additive Funktion $g$ wächst auf der jeweils invers transformierten Zielgröße. Nichtdefinierte oder nichtendliche Transformationen schließen die betreffende Form aus. Für $g$ gilt derselbe Gliederhaushalt, bei einer Suchbreite von eins. Anschließend konkurrieren die rücktransformierten Vorhersagen in den ursprünglichen Einheiten. Die drei Einstellungen sind über das [Discovery-SDK](../java-discovery-sdk.md#eine-formel-mit-neuen-gliedern-aufbauen) zugänglich.

| Trainingsziehung | Automatisch relativ, ein Pfad | Drei Pfade | Drei Pfade und äußere Funktionen | Irgendeine passende Formel, ein Pfad | Drei Pfade | Drei Pfade und äußere Funktionen |
|---|---:|---:|---:|---:|---:|---:|
| 41871 | 136 | 141 | 142 | 143 | 148 | 150 |
| 121 | 136 | 136 | 136 | 143 | 144 | 146 |
| 2025 | 136 | 136 | 135 | 146 | 149 | 149 |
| 777 | 133 | 136 | 135 | 141 | 144 | 144 |

Die linke Hälfte verwendet die gewählte Formel aus der relativen Validierung. Rechts darf ein diagnostischer Auswerter rückblickend unter allen zurückgegebenen Formeln wählen. Das beschreibt die Reichweite dieses Kandidatenbestands. Über beide äußeren Prüfbereiche getrennte Gewinner würden diese Reichweite überschätzen. Auch die Vereinigung über verschiedene Ziehungen ist diagnostisch. Mit beiden Erweiterungen erhält mindestens eine Ziehung für 155 verschiedene Aufgaben eine erfolgreiche Formel, für 85 Aufgaben gelingt dies in keiner der vier Ziehungen. Die vier Ziehungen teilen dieselben externen Prüfpunkte.

Allein die drei Pfade gewinnen bei relativer Auswahl neun Aufgaben-Ziehungs-Paare und verlieren eines. Bei gewöhnlicher Rangfolge steigen die vier Werte von 133/126/128/130 auf 136/126/128/132. Die äußeren Funktionen ergänzen zwei Transform-Aufgaben auf jeweils zwei Ziehungen. Bei der relativen Auswahl stehen vier zusätzliche Treffer fünf Verlusten gegenüber. Die reguläre Rangfolge behält ihre vier Anzahlen mit einem Tausch auf der zweiten Ziehung. Die äußeren Funktionen sind deshalb einzeln zuschaltbar. Die Breite drei kostete über 960 Anpassungen im ersten gepaarten Lauf 56,8 statt 42,8 Sekunden. In einem separaten gepaarten Lauf kosteten die äußeren Funktionen weitere 10,8 Sekunden, von 50,5 auf 61,4. Die Zeiten messen die SDK-Suche in diesem Lauf. [Breitenvergleich](scientific-equation-discovery/beam/summary.tsv) · [Äußere Funktionen](scientific-equation-discovery/outer-functions/summary.tsv) · [Paarentscheidungen je Aufgabe](scientific-equation-discovery/outer-functions/decisions.tsv)

## Welche Aufgaben fehlen?

| Aufgabengruppe im Hauptlauf | Aufgaben | Automatisch relativ | Irgendeine passende Formel | Ohne passende Formel |
|---|---:|---:|---:|---:|
| Transform | 111 | 62 | 62 | 49 |
| Populationswachstum | 24 | 14 | 15 | 9 |
| Chemische Reaktionen | 36 | 29 | 31 | 5 |
| Materialwissenschaften | 25 | 13 | 15 | 10 |
| Oszillatoren | 44 | 24 | 27 | 17 |
| **Gesamt** | **240** | **142** | **150** | **90** |

Die beiden Oszillatoren `po24` und `po36` zeigen unterschiedliche Ursachen. Für `po24` senkt die Breite drei bei der regulären Auswahl den maximalen inneren Fehler von 169,74 % auf 5,45 % und den äußeren von 38,13 % auf 0,45 %. Bei `po36` erreicht der sechstplatzierte Kandidat 1,37 % innen und 1,31 % außen. Der reguläre Sieger kommt außen auf rund 296 % und der relativ ausgewählte auf rund 2.881 %. Die zusätzliche Formel allein löst hier das Auswahlproblem noch nicht. [Formeln, Ränge und Fehler](scientific-equation-discovery/beam/oscillator-examples.tsv)

Von den 90 Aufgaben ohne Treffer liegt bei der besten verfügbaren Formel der maximale relative Fehler für zwölf Aufgaben oberhalb von 10 % bis einschließlich 20 %, für zehn über 20 % bis 50 %, für 19 über 50 % bis 100 % und für 49 über 100 %. Diese Abstände ergeben sich bei unveränderter Zehnprozentgrenze. [Fehlergruppen und Einzelaufgaben](scientific-equation-discovery/outer-functions/pool-loss-summary.tsv) · [Erreichbare Fehler je Aufgabe](scientific-equation-discovery/outer-functions/pool-loss-cases.tsv)

Die beiden neuen Transform-Treffer demonstrieren die Grenze der numerischen Prüfung. Die Aufgaben `I.15.1_1_0` und `II.13.34_1_0` haben nach Umbenennen der Variablen dieselbe mathematische Referenz. Die ausgewählten Näherungen halten im Hauptlauf an allen externen Punkten maximale relative Fehler von 8,59 % bzw. 8,50 % ein. Auf der positiven Geraden $x_0=x_1=t$, $x_2=1$ ist der Kehrwert der Referenz konstant $-\sqrt{2}$. Für die Kehrwerte der gefundenen Formeln ergeben sich bei $t=1$ Ableitungen von rund 0,01547 und 0,01557. Damit können beide Ausdrücke auch bis auf einen konstanten Faktor nicht mit der Referenz übereinstimmen. Für diese Diagnose wurden die veröffentlichten Referenzen erst nach Festlegung der Modelle ausgewertet. [Vollständige Formeln und exakte Gegenrechnungen](scientific-equation-discovery/outer-functions/new-transform-structure.tsv)

Bei allen 111 Transform-Aufgaben ergibt die begrenzte algebraische Nachprüfung des relativ ausgewählten Modells im Hauptlauf fünf exakte Identitäten und 13 weitere Gleichheiten bis auf einen von null verschiedenen konstanten Faktor. Von 62 numerisch erfolgreichen Aufgaben bleiben 44 ohne algebraische Bestätigung. Bei vier Kandidaten wurde das individuelle Speicherbudget erreicht, bei einem das Zeitbudget. Die beiden nachgewiesenen Gegenbeispiele oben sind ein stärkeres Ergebnis als eine ausgebliebene Bestätigung. [Ergebnisse für alle 111 Aufgaben](scientific-equation-discovery/outer-functions/transform-symbolic.tsv) · [Nachprüfverfahren](../../scripts/audit-scientific-beam-structure.py)

Eine gesonderte [Prüfung der Eingangsdaten](scientific-equation-discovery/beam/input-collisions.tsv) untersucht, ob genau dieselben Eingabewerte innerhalb einer Aufgabe unterschiedliche Vorhersagen erfordern. Unter 2.232.143 externen Messpunkten ist keine vollständige Eingabe innerhalb derselben Aufgabe doppelt, auch nach Zusammenlegen beider Synth-Bereiche. Ein Widerspruch dieser Art verhindert hier keine 100 %. Über die Eindeutigkeit oder Auffindbarkeit eines zugrunde liegenden Gesetzes sagt das nichts aus. Bereits bei einer Variablen können zu endlich vielen Beobachtungen unendlich viele Funktionen passen, die sich an einem neuen Punkt unterscheiden.

## Übertragung auf unabhängig erzeugte Daten

Eine unabhängige Kontrolle verwendet das Gesetz $y=0{,}375+2\sin(x_0x_1)-\sin(x_1x_2)$. Eine vierte Messgröße korreliert mit dem Ergebnis. Bei 48 Trainingsbeobachtungen und einem Budget von zwei Gliedern beträgt der größte Fehler der bisherigen automatischen Auswahl auf 256 neuen Punkten 5,76. Sogar die im Rückblick beste frühere Formel bleibt bei 3,03. Mit Breite drei wählt der Solver beide gesuchten Terme und erreicht $8{,}88\times10^{-16}$. Bei einer schwächer korrelierten Hilfsgröße gelingt die Rekonstruktion auch mit einem Pfad. [Regressionstest](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ForwardEquationSearchTest.java)

Eine zweite Kontrolle verwendet $g=2+0{,}45x_0x_1-0{,}75x_2$ mit 192 Trainings- und 256 neuen Punkten aus einem erweiterten Bereich. Für $\log(g)$ fällt der maximale absolute Fehler des automatischen Siegers von 0,0154 auf $5{,}72\times10^{-15}$, für $-\exp(g)$ von 0,2297 auf $1{,}21\times10^{-13}$. Für $\exp(g)$ und $1/g$ erreicht bereits die vorherige Suche Rundungsgenauigkeit. [SDK-Kontrollversuch](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificOuterFunctionTest.java)

## Entwicklung in Richtung vollständiger Abdeckung

1. **Neue Formeln erzeugen.** Der Weg zu 90 % (216 Aufgaben) verlangt selbst bei perfekter Auswahl für mindestens 66 weitere Aufgaben passende Kandidaten im Hauptlauf. Vorrang haben rekursive Zerlegungen und gemeinsam angepasste nichtlineare Parameter. Ein Beispiel für die Zielklasse ist $a\exp(-bt)\sin(\omega t+\phi)$, bei dem die Dämpfung und die Frequenz unterschiedliche Teile der gesamten Formel bestimmen. Eine sinnvolle Gegenprobe sind zuvor festgelegte Aufgaben mit unabhängiger Variation der Parameter, Eingangsbereiche und Messfehler. Bei Transform und Oszillatoren fehlen die meisten Kandidaten.
2. **Extrapolation vorhersagen.** Für Aufgaben wie `po36` können unterschiedliche Block- und Randteilungen der Trainingsdaten zeigen, welche Kandidaten außerhalb ihres Anpassungsbereichs stabil bleiben. Eine neue Auswahl sollte auf denselben eingefrorenen Formeln gegen die heutige relative Auswahl antreten. In realen Messreihen kann das SDK Messpunkte vorschlagen, an denen sich plausible Formeln besonders stark unterscheiden.
3. **Numerischen und symbolischen Fortschritt getrennt messen.** Ein zusätzlicher numerischer Treffer kann auf einer Näherung beruhen. Für Aussagen über Gesetzesfindung braucht es zusätzlich einen algebraischen Vergleich oder einen anderen unabhängigen Nachweis. Für Fortschritte über diesen Datenstand hinaus sind bisher unbenutzte Aufgabenfamilien mit vorab fixierten Budgets, Metriken und Protokollen erforderlich.

## Reproduktion

Java 25, Maven und die [anonymisierten, gehashten Daten](separable-equation-discovery.md#reproduktion-mit-java-25) verwenden. Das Beispiel setzt je einen vorbereiteten Datenordner mit dem Namen des Seeds voraus.

```bash
daten="$PWD/target/srbench"
ziehungen="$daten/41871:$daten/121:$daten/2025:$daten/777"
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificBeamData="$ziehungen" \
  -DscientificBeamOutput="$PWD/target/breite"
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificBeamData="$ziehungen" \
  -DscientificBeamOuter=true -DscientificBeamOutput="$PWD/target/aussen"
python3 scripts/audit-scientific-input-collisions.py "$daten/41871"
```

Die Spalten `standard` und `relative` enthalten die beiden Entscheidungen aus Trainingsdaten. Die Spalte `pool` verlangt, dass ein einzelnes Modell alle externen Prüfungen besteht. Die Option `-DscientificBeamDiagnostics=true` schreibt zusätzlich Fehler je Kandidatenbestand. Auswertung mit `python3 scripts/summarize-scientific-pool-loss.py LAUF AUSGABE`. Die Option `-DscientificBeamExamples=lsr_synth_phys_osc_po24,lsr_synth_phys_osc_po36` schreibt die Formeln und Fehler für die beiden Oszillatoren. Die Dateien [der ersten](scientific-equation-discovery/beam/decisions.tsv) und [der zweiten Paarung](scientific-equation-discovery/outer-functions/decisions.tsv) halten für jede der vier Ziehungen alle 240 Entscheidungen fest.

Für die strukturelle Nachprüfung alle 111 Transform-Auswahlen des Hauptlaufs exportieren. Der Rohdatenpfad enthält die sechs geprüften Parquet-Dateien. Die Linux-Prüfung begrenzt jeden einzelnen algebraischen Vergleich auf 20 Sekunden und zusätzlich 200 MiB virtuellen Adressraum.

```bash
ids=$(awk -F '\t' '$2=="lsr_transform" {print $1}' "$daten/41871/manifest.tsv" | paste -sd, -)
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificBeamData="$daten/41871" \
  -DscientificBeamOuter=true -DscientificBeamExamples="$ids" \
  -DscientificBeamOutput="$PWD/target/struktur"
OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 python3 scripts/audit-scientific-beam-structure.py \
  --run target/struktur --data-dir target/llm-srbench-source \
  --output target/struktur/transform-symbolic.tsv --seconds 20 --memory-mib 200
```

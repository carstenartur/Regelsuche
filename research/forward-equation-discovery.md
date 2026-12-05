# Wissenschaftliche Gleichungen schrittweise aufbauen

## Wann reichen die bisherigen Glieder aus?

Der frühere additive Suchweg passt mehrere Terme gleichzeitig an und entfernt anschließend schwache Beiträge. Die Vorwärtssuche beginnt mit dem Mittelwert. In jedem Schritt berechnet sie, welcher zusätzliche Term den noch unerklärten Anteil der Zielgröße am stärksten senken kann. Dabei zieht sie von jedem Vorschlag den Anteil ab, der schon durch die gewählten Terme erklärt ist. Danach passt der gemeinsame QR-Löser **alle** Koeffizienten erneut an. Für jede akzeptierte Stufe entstehen eine auswertbare Formel und eigene Fehlerwerte auf den zurückgehaltenen Messpunkten.

Der Kandidatenbestand umfasst unter anderem Potenzen, Produkte, trigonometrische Funktionen und begrenzte Kombinationen zweier Spalten. Auf höchstens sechs Eingangsgrößen und mindestens zwölf Anpassungszeilen können bis zu zehn Glieder hinzukommen. Sonst bleibt die Mittelwertstufe. Ein Schritt kann nur einen im Bestand enthaltenen Term ergänzen. Eine gierige Entscheidung kann eine gute Kombination verfehlen, etwa wenn zwei Glieder erst gemeinsam ein messbares Signal zeigen.

Die Anpassung endet, wenn das gewählte Fehlerziel erreicht ist, das Budget erschöpft ist oder die verbleibenden Vorschläge den Anpassungsfehler zu wenig senken. Die Mindestverbesserung berücksichtigt die Zahl der Anpassungspunkte und die Größe des durchsuchten Bestands. Für die Entscheidung des Anwenders bleiben zwei getrennte Messungen verfügbar. Aufrufer können die erste Stufe anfordern, die **sowohl im Inneren als auch am Rand** den gewünschten NMSE erreicht. Eine leere Antwort bedeutet, dass keine validierte Stufe diese Anforderung erfüllt. Die Grenzprüfung ersetzt keinen Test an neuen Daten. [Java-Beispiel](../java-discovery-sdk.md#eine-formel-mit-neuen-gliedern-aufbauen)

## Kontrollmessung auf vollständigen Serien

Aus 48 Beobachtungen in zwölf Serien sollte Regelsuche das Gesetz

$$
y=0{,}375+1{,}75x_0x_1-1{,}125x_2x_3+0{,}625x_0x_3
$$

bestimmen. Nach der Anpassung wurden alle Zwischenstufen auf 128 neuen Punkten im bisherigen Bereich und 128 neuen Punkten mit erweiterter Eingangsgröße ausgewertet. Der externe Fehler ist der größte absolute Fehler über alle 256 Punkte. Die beiden NMSE-Spalten stammen allein aus den zurückgehaltenen Trainingsserien.

| Stufe | Hinzugefügtes Glied | NMSE innen | NMSE Rand | Externer Fehler |
|---:|---|---:|---:|---:|
| 0 | Mittelwert | 1,0073 | 1,0076 | 10,8313 |
| 1 | $x_0 x_1$ | 0,2048 | 0,3284 | 4,9392 |
| 2 | $x_0 x_3$ | 0,1053 | 0,0742 | 2,7759 |
| 3 | $x_2 x_3$ | 1,81 × 10⁻³¹ | 6,14 × 10⁻³² | 5,33 × 10⁻¹⁵ |

Die erste ausreichend genaue Stufe hängt vom Ziel ab. Für eine beidseitige Validierungs-NMSE von höchstens 0,11 genügen zwei Terme, für 10⁻¹² werden drei benötigt. Die frühere Auswahl erreichte einen externen Fehler von 3,7992. Eine andere Kontrollgleichung aus Sinus und Produkt hat bereits der Standard zuverlässig getroffen. Bei gegensinnig verrauschten Wiederholungsmessungen blieb die Vorwärtssuche für eine Konstante bei Stufe null und für ein affines Gesetz bei einem Term. Sie meldete die unerreichbare Validierungsgrenze null als unerfüllt. [Gesetze, Wiederholungen und SDK-Prüfung](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificForwardTransferTest.java)

## Ein früheres Modell auf neue Messungen übertragen

Ein unabhängiger Test verwendet 384 Ausgangsbeobachtungen der Form $f(x)=x_0^2+\sin(x_1+x_2)$. Für eine neue Kalibrierung $y=1{,}75 f(x)-0{,}4375$ erhält der Solver 18 neue Beobachtungen in neun Serien. Auf 512 weiteren Punkten erreichte das für sich angepasste Zielmodell einen maximalen absoluten Fehler von 10,7034. Die unveränderte frühere Formel erreichte 5,9852, die auf dem neuen Anpassungsteil kalibrierte Formel 1,78 × 10⁻¹⁵. Bei einer unabhängigen Zielgeraden gelangte die gewöhnliche Suche mit und ohne frühere Formel auf 2,66 × 10⁻¹⁵. Diese Weitergabe eines früheren SDK-Ergebnisses ist explizit. Der reguläre Benchmark wurde ohne übergebene Modelle und ohne Zugriff auf die Referenzgleichung gelöst. [Unabhängiger SDK-Test](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificPriorTransferTest.java)

## Vereinfacht eine gebundene Form das rekonstruierte Gesetz?

Als weitere Option prüft der Solver einen Achsenabschnitt von null und Steigungen mit Betrag eins und dem Vorzeichen der frei angepassten Steigung. Verbleibende freie Koeffizienten werden neu geschätzt. Ein an der Residuenquadratsumme und der Parameterzahl orientiertes Informationskriterium auf dem Anpassungsteil begrenzt die Vorschläge. Auf drei zuvor festgelegten Kontrollgesetzen mit auf Float32 gerundeten Beobachtungen gewann die Option drei exakte Rekonstruktionen. Bei drei gepaarten Gegenproben mit einem tatsächlichen Versatz von 1/256 und einer Änderung der Steigung von 1/128 blieben die kleinen Effekte erhalten. [Kontrollversuch](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/NestedSeparableTransferTest.java)

Auf Transform steigt die Zahl algebraisch bis auf einen Faktor bestätigter **sparsam ausgewählter** Formeln je Ziehung von 42 auf 45, 42 auf 45, 46 auf 46 und 47 auf 51. Bei strenger Identität bleibt die Anzahl jeweils 20, 22, 22 und 20. Im Hauptlauf führt dieselbe Erweiterung bei der gewöhnlichen Rangfolge von 38 auf 35 bestätigte Formeln. Die Option mit Bindungen und die Vorwärtssuche lassen sich getrennt wählen. [Vergleich über vier Ziehungen](scientific-equation-discovery/simplification/parsimonious-seeds.tsv) · [Symbolische Einzelentscheidungen](scientific-equation-discovery/simplification/symbolic.tsv)

## LLM-SRBench im Vergleich zum vorherigen SDK

Alle Verfahren sehen dieselben höchstens 1.024 Trainingsbeobachtungen je Aufgabe. Formeln und Entscheidungen für alle vier Ziehungen werden festgelegt, bevor der Prüfer die externen Zielwerte lädt. Der [Datenstand](scientific-equation-discovery.md#benchmarkprotokoll) umfasst 240 Aufgaben. Für einen Synth-Treffer muss eine Formel die relative Zehnprozentgrenze an jedem inneren und äußeren Testpunkt einhalten. Der frühere SDK-Stand ist [PR 1484 bei 49e28e5](https://github.com/carstenartur/Regelsuche/tree/49e28e5926684fa307e3b8bcbd89c5c40b97d70a).

| Ziehung | Vorher, normale Rangfolge | Mit Vorwärtssuche | Vorher, relative Auswahl | Mit Vorwärtssuche und relativer Auswahl | Nur Vorwärtspfad, normale Rangfolge |
|---|---:|---:|---:|---:|---:|
| 41871 | 132 | 133 | 135 | 136 | 27 |
| 121 | 125 | 126 | 133 | 136 | 24 |
| 2025 | 128 | 128 | 133 | 136 | 26 |
| 777 | 128 | 130 | 132 | 133 | 27 |

Die zusätzlichen numerischen Treffer stammen aus Synth. Auf den 111 Transform-Aufgaben und in der Gruppe der 14 zuvor reservierten Ausgangsgesetze bleiben die Entscheidungen über Erfolg und Misserfolg gegenüber der jeweils passenden früheren Auswahl gleich. Die relative Auswahl gewinnt über die vier Trainingsziehungen acht Aufgaben-Ziehungs-Paare und verliert keines. In der normalen Rangfolge kommen sieben solche Paare hinzu und drei gehen verloren. Die vier Ziehungen teilen die externen Testpunkte und sind keine vier unabhängigen Benchmarks. Im Hauptlauf enthalten die gesamten zurückgegebenen Ranglisten mit und ohne Vorwärtssuche eine erfolgreiche Formel für dieselben 60 Transform- und 83 Synth-Aufgaben. Einige Aufgaben werden jetzt automatisch besser gelöst, indem weitere geeignete Darstellungen beim Modellvergleich gewinnen.

Beim Oszillator `po19` senkt eine Vorwärtsformel mit vier Termen den maximalen relativen äußeren Fehler der regulären Auswahl im Hauptlauf von rund 134 % auf 1,13 %. Beim Wachstumsgesetz `bpg13` erreicht die letzte Stufe mit zehn Termen 4,70 % im inneren und 2,45 % im äußeren Bereich. Für `matsci25` liefert dagegen die reguläre Auswahl mit Vorwärtssuche eine ungeeignete Formel. Die relative Auswahl behält hier eine erfolgreiche zerlegbare Formel. Im unabhängigen algebraischen Hauptlauf behält bei der Vorwärtserweiterung jede der 111 Transform-Aufgaben ihre bisherige Einstufung (normale Auswahl 38 Bestätigungen mit 15 Identitäten, relative Auswahl 23 mit fünf, sparsame Auswahl 42 mit 20). [Gepaarte Vergleiche](scientific-equation-discovery/forward/paired.tsv) · [Summen](scientific-equation-discovery/forward/summary.tsv) · [Aufgaben mit unterschiedlichen Entscheidungen](scientific-equation-discovery/forward/changes.tsv)

## Reproduktion

Die [Anleitung zum vierfachen Lauf](separable-equation-discovery.md#reproduktion-mit-java-25) bereitet die Datenordner vor und führt `ScientificCompositionBenchmarkTest` aus. Die Ergebnisse enthalten zusätzlich `forward-path.tsv` mit Gliederzahl, beiden Fehlern und der vollständigen Formel für jede validierbare Stufe. Eine nicht endliche Vorhersage auf einer internen Prüfmenge schließt eine Stufe aus. Die Spalte `terms` gibt auch dann ihre ursprüngliche Position an.

```bash
ausgabe="$PWD/target/scientific-composition"
python3 scripts/summarize-scientific-composition.py --forward "$ausgabe/vorwaerts" \
  "$ausgabe/llm-srbench-data" "$ausgabe/llm-srbench-data-121" \
  "$ausgabe/llm-srbench-data-2025" "$ausgabe/llm-srbench-data-777"
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=ForwardEquationSearchTest,ScientificForwardTransferTest,NestedSeparableTransferTest,ScientificPriorTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Für die Varianten mit Koeffizientenbindungen erzeugt derselbe Python-Aufruf mit `--constraints` eine eigene Zusammenfassung. Die Summen-Datei nennt in den Spalten `gains` und `losses` jeweils die Abweichungen gegenüber `bisher` (vor der zerlegbaren Suche). Für den hier beschriebenen Vorwärtsvergleich sind `zerlegt` gegen `forward` sowie `kombiniert` gegen `forward_relativ` die passenden Paarungen. Die [algebraische Nachprüfung](separable-equation-discovery.md#reproduktion-mit-java-25) akzeptiert die Variantennamen aus diesen Dateien.

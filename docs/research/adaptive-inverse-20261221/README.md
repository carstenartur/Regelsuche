# Adaptive Inverssuche mit alternativen Zweigen

21. Dezember 2026. Vergleich zum [vorigen Versuchsstand](../inverse-tree-20261221/README.md) auf Basis von #1770. Die neue Option `adaptive-inverse` ist Teil des mathematischen Kerns und über Java und die CLI erreichbar. Sie ist standardmäßig ausgeschaltet.

## Bestand und Implementierung

| Ansatz | Bereits vorhanden | Hinzugefügt |
|---|---|---|
| Unbekannte Teilbäume | RecursiveBranchCandidates, ShiftedFactorCandidates und CoupledSubtreeCandidates rekonstruieren gekoppelte Terme. InverseTreeCandidates kann einzelne Eingangsspalten entfernen. | Die Suche probiert einen unbekannten transformierten Summanden oder Faktor vor oder nach einer äußeren Funktion. Den verbleibenden inneren Ausdruck schätzt sie als affine Kombination zweier transformierter Koordinaten. |
| Mehrdeutige Inversen | NestedDecompositionCandidates verwendet asin und acos. NestedPhaseSearch prüft periodische Modelle. | Gemeinsames Bestimmen der Zweige aus drei Stützpunkten für Sinus, Kosinus und Quadrate einer affinen Funktion zweier Eingänge. |
| Rauschen | RobustEquationFit bietet Huber-Gewichte, MAD und spektrale Schätzung. PooledRepeatNoise nutzt wiederholte Beobachtungen. | Fortpflanzung der Ableitung des inversen Pfads und bis zu vier gewichtete QR-Anpassungen mit begrenztem Ausreißereinfluss. |
| Budget und Wiederverwendung | AdaptiveBranchCandidates verteilt Arbeit auf verschiedene Suchverfahren. ScientificSearchMemory hält Aktionsstatistiken vor. | Zwischenspeicherung der Teilbaumwerte und der paarweisen normierten Skalarprodukte je Aufruf. Reihenfolge nach dem Zusammenhang mit dem jeweils transformierten Ziel. Früher Abbruch bei nahezu exakter Projektion. |

## Grenzen des Verfahrens

Die Suche verwendet 24 verteilte Anpassungszeilen und höchstens sechs Eingabespalten. Pro Spalte erzeugt sie bis zu neun Merkmale einschließlich Logarithmus, Sinus, Kosinus, Wurzel, Exponentialfunktion, Kehrwert, Kehrwert des Sinus und Quadrat. Über eine Warteschlange erweitert sie jeden Zielpfad rekursiv um bis zu zwei Schritte. Beispiele sind zuerst das Teilen durch sin(z) und dann artanh oder zuerst log und dann das Subtrahieren von cos(z). Pro Pfad ist ein solcher Geschwisterterm möglich. Beliebige Teilbäume mit freien Koeffizienten auf beiden Seiten sind damit weiterhin nicht abgedeckt.

Für die Zweigsuche wird die erste Stützstelle auf den Hauptzweig gelegt. Zwei weitere Punkte werden über eine große Dreiecksfläche ausgewählt. Die Suche kombiniert beide Spiegelungen und bis zu drei Perioden in beide Richtungen. Bei Quadraten probiert sie beide Vorzeichen. Sie setzt eine affine Phase voraus und prüft zunächst die übrigen Stichprobenwerte, anschließend alle Anpassungszeilen. Starke Schwankungen, größere Frequenzen oder nichtlineare Phasen können die Rekonstruktion verhindern. Die strenge Zweigprüfung selbst ist für rauschfreie Daten ausgelegt.

Die Gewichtung schätzt Fehler in der Originalskala durch Division des transformierten Residuums durch die Ableitung des inversen Pfads. Der QR-Löser skaliert die Zeilen mit dem Kehrwert des Ableitungsbetrags und der Wurzel des Huber-Gewichts. Die endgültige Prüfung erfolgt vorwärts auf allen Anpassungszeilen. Zugelassen sind numerisch genaue Treffer oder Kandidaten mit Fehlernorm unter fünf Prozent der Norm des zentrierten Ziels. Bereichsproben und die gemeinsame Anpassung bleiben erhalten. Nur ein Vorschlag wird übergeben.

## Vergleich

Beide Portfolios haben die gleichen Obergrenzen von je 20 Millionen Einheiten für Erzeugung und Anpassung, 63 Knoten, Tiefe zwölf, zwölf Parametern, 20 Iterationen und einer kooperativen Frist von 30 Sekunden. Im neuen Portfolio steht die zusätzliche Suche nach inverse-tree vor adaptive-branches. Sie darf höchstens drei Millionen Erzeugungseinheiten des Gesamtbudgets verwenden. Diagnosen und Wiederanpassungen der engeren Auswahl erfolgen separat. Einheiten sind keine Laufzeitmessung.

Der Versuch verwendet die 627 gespeicherten Referenzergebnisse der vorigen Untersuchung und 120 neu berechnete Referenzen. Alle 747 Varianten wurden neu berechnet. Die externen Eingaben und Sollwerte werden erst nach der Auswahl gelesen. An jedem Prüfpunkt muss die Vorhersage endlich sein und der absolute Fehler höchstens 1e-8 + 1e-6 · |y| betragen. Das ist eine numerische Trefferregel. Verrauschte Fälle werden zusätzlich über den relativen L2-Fehler bewertet.

| Gruppe | n | Sparsame Auswahl vorher → nachher | Validierung vorher → nachher |
|---|---:|---:|---:|
| Historische Problemfälle aus 171 Strukturgruppen | 444 | 7 → 7 | 8 → 7 |
| Frühere ERBench-Ziehungen aus 40 Gruppen | 80 | 31 → 31 | 33 → 33 |
| Drei frühere Ziehungen einer weiteren Gruppe | 3 | 3 → 3 | 3 → 3 |
| Frühere tiefe Nenner | 12 | 12 → 12 | 12 → 12 |
| Frühere synthetische Familien | 56 | 45 → 48 | 45 → 48 |
| Frühere Kontrollfamilien | 32 | 31 → 31 | 31 → 31 |
| Neue gezielte Familien | 72 | 39 → 48 | 39 → 48 |
| Neue Kontrollfamilien nach Festschreiben des Codes | 48 | 11 → 32 | 11 → 32 |

Die neuen Familien bestehen aus jeweils acht Ziehungen mit zufälligen Koeffizienten, vertauschten Eingängen und einem nach außen verschobenen Prüfintervall. Die 48 Kontrollen nutzen andere Funktionen, Bereiche und Stichprobengrößen. Sie stammen aus selbst konstruierten Testfamilien. Alle ERBench-Strukturen waren bereits Gegenstand früherer Auswertungen. Es gibt keine neue unabhängige ERBench-Bestätigung und keine offizielle Wettbewerbswertung.

Bei den 48 Kontrollen erreichte je ein Lauf pro Variante die Frist. Die Wiederholungen mit identischer Frist bestätigten beide ursprünglichen Trefferentscheidungen. Die Rohdaten der ersten Läufe bleiben erhalten. Zwei historische Fälle je Variante erreichten das Auswertungslimit.

### Welche Familien tragen den Gewinn?

| Neue Familie | Sparsame Auswahl je acht Fälle |
|---|---:|
| cos(z) + exp(t) | 0 → 8 |
| sin(z) · tanh(t) | 8 → 8 |
| exp(sin(z) + t) | 8 → 8 |
| Sinus einer affinen Phase | 8 → 8 |
| Kosinus einer affinen Phase | 7 → 8 |
| Quadrat mit Vorzeichenwechsel | 8 → 8 |
| Gemischter nichtlinearer Kontrollfall | 0 → 0 |
| log(z) · atan(t) | 0 → 8 |
| tanh(cos(z) + t) | 0 → 8 |
| Sinus oder Kosinus mit gegenläufigen Argumenten | 3 → 8 |
| Dritte Potenz | 8 → 8 |
| Vier Rauschfamilien | jeweils 0 → 0 |

### Beitrag der einzelnen Verfahren

Die isolierten Versuche vergleichen die Rohformel vor der gemeinsamen Nachanpassung. Für jeden der 747 Fälle wurden die vollständige Methode und vier Varianten mit je einem abgeschalteten Baustein unter derselben Obergrenze ausgeführt. Die Unterschiede sind nicht additiv.

| Isolierter Generator | Treffer auf den 120 neuen Fällen |
|---|---:|
| Vollständig | 72 |
| Ohne transformierte Geschwisterterme | 32 |
| Ohne alternative Zweige | 40 |
| Ohne robuste Neugewichtung | 72 |
| Ohne Gram-Matrix-Cache, Priorisierung und frühen Projektionsabbruch | 56 |

In der letzten Variante bleiben die Merkmalswerte verfügbar. Die 16 zusätzlichen Treffer betreffen das Gesamtpaket der drei Optimierungen. Ohne diese Optimierungen erreichen 56 der 120 Suchen das Erzeugungslimit, mit ihnen keine. Historisch sinkt diese Zahl von 42 auf 12. Der neue isolierte Generator löst dort in keiner Variante einen Fall. Auf den früheren 80 ERBench-Ziehungen trifft die statische Variante achtmal, die adaptive siebenmal.

In 28 der 32 Rauschfälle liefern beide isolierten Anpassungen endliche Fehler. Mit Gewichtung sinkt der Median von 0,000278 auf 0,000103. 19 Fehler werden kleiner und neun größer. Die vier Fälle ohne beidseitige Vorhersage sind in diesem Median nicht enthalten. Im gesamten Portfolio bleibt der Median der sparsamen Auswahl über alle 32 Fälle bei 0,000525. In einer Ausreißerfamilie sinkt er von 0,01812 auf 0,00467, in der zweiten steigt er von 0,00226 auf 0,00289. Die robuste Anpassung ist deshalb nur als gezielte Option begründet.

### Historische Regression

Auf 433 beidseitig endlichen historischen Fällen sinkt der Median der sparsamen Auswahl von 0,02043 auf 0,02024. Zehn Fehler sinken, neun steigen. Die Zahl der Fälle mit einer korrekten Formel in der Rangliste bleibt bei zehn. Die zusätzliche Suche liefert 322 Vorschläge. Der Median der alternativen Validierungswahl sinkt auf 431 beidseitig endlichen Fällen von 0,02110 auf 0,02080, zugleich geht ein strenger Treffer verloren.

Die Nachprüfung zeigt die Ursache. Ein zusätzlicher Vorschlag belegt Rang zwei. Die richtige Formel verschiebt sich von Rang 15 auf 16. Nach Filterung und Entfernen von Duplikaten überschreitet sie damit die Grenze von zwölf Alternativen in ExtrapolationAudit. Ein nachträglicher Einzelversuch mit 13 Plätzen stellt den alten Treffer wieder her. Dieser gezielte Test begründet keine allgemeine Änderung. Die Auswahllogik und das Standardportfolio bleiben unverändert.

## Reproduktion

JDK 25, Maven, Python und NumPy werden benötigt. Nach der Kompilierung erzeugt das Skript in einem neuen Arbeitsverzeichnis die 120 synthetischen Fälle und prüft beide Portfolios sowie die fünf isolierten Varianten. Für die vollständige Wiederholung die sechs Verzeichnisse history, prior, independent, safety, laws und confirm aus dem privaten Archiv vor dem Start in das Arbeitsverzeichnis übernehmen.

```sh
mvn -B -ntp -pl regelsuche-math-algorithms -am test-compile
here="$PWD/docs/research/adaptive-inverse-20261221"
mkdir new-run && cd new-run
bash "$here/reproduce.sh"
```

Im privaten Archiv reproduziert `python analyze.py` aus den Rohdaten die Dateien pairs.tsv und summary.tsv. Die Spalten std und val bezeichnen die beiden Auswahlen, all und die vier Vergleichsspalten die isolierten Varianten. Der Diagnoseversuch mit 13 Plätzen bleibt im privaten Archiv. Keine Änderung der Standardeinstellungen und keine erneute Einreichung.

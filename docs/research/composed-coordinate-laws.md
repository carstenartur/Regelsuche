# Zusammengesetzte Koordinaten in empirischen Gleichungen

Eine außen sichtbare Abhängigkeit kann einfacher werden, wenn man einen messbaren Vorfaktor entfernt. Die zusätzliche SDK-Option `withComposedCoordinateLaws()` prüft anhand anonymer Messspalten Gleichungen der Form

\[
 y=m(x)\,L(a+b\,u(x)+c\,v(x)).
\]

Ein zweiter innerer Term ist optional. Zu den äußeren Funktionen gehören Identität, Kehrwert, Quadratwurzel, Kehrwert der Quadratwurzel und Exponentialfunktion. Bei Wurzeln und Exponentialfunktionen darf die gesamte Antwort nach Division durch `m` negativ sein. Dafür muss eine einzige Vorzeichenwahl zu allen Anpassungszeilen passen. Die Daten bestimmen die Eingangsgrößen, Operatoren sowie den Achsenabschnitt und die ein oder zwei Steigungen. [SDK-Beispiel](../java-discovery-sdk.md#zusammengesetzte-koordinaten-hinter-potenzen-und-quotienten)

## Suchraum und Grenzen

Der Sucher verlangt mindestens 36 Anpassungszeilen und höchstens acht Eingänge. Für den Vorfaktor konkurrieren die Konstante eins, einzelne Eingänge und ihre Kehrwerte sowie Produkte und geordnete Quotienten zweier verschiedener Eingänge. Innen erzeugt er Spalten, Summen, Differenzen, Produkte und Quotienten. Quadrat, Wurzel, Sinus, Kosinus, Logarithmus und Exponentialfunktion können auf eine dieser Koordinaten angewandt werden. Maximal 768 gültige, nichtkonstante Koordinaten gehen in die Vorauswahl ein. Auf bis zu 48 Anpassungszeilen vergleicht das Verfahren die linearisierte Zielgröße mit diesen Spalten. Nach dem am stärksten korrelierenden ersten Term prüft es für jeden zweiten die zusätzlich erklärte Varianz. Ab 98,5 % erklärter Varianz werden maximal 16 Hypothesen mit allen Anpassungszeilen neu geschätzt. Die zwei Validierungsgruppen bleiben bis zur üblichen Modellwahl unbenutzt.

Die arithmetischen Operationen behalten ihre realen Java-`double`-Definitionsbereiche. Ein nichtendlicher Term, eine Division durch einen Nullfaktor oder ein unzulässiger Vorzeichenwechsel verwirft die jeweilige Anpassung. Auch der wiederhergestellte vollständige Ausdruck muss auf allen Anpassungszeilen endlich sein. Eine Vorhersage an einer neuen Stelle mit negativem Radikanden liefert `NaN`. Eine spätere Definitionslücke ist auch bei kleinen beobachteten Fehlern möglich. Im eingeschränkten Suchraum können die endliche Vorauswahl und eine schwache Korrelation aller Einzelterme geeignete Kombinationen übersehen.

Der frühere lokale Wurzelversuch linearisierte verschobene Gleichungen der Form \((y-c)^2\) und kombinierte bis zu zwei Terme. Die neue Option sucht multiplikative Vorfaktoren, komponierte Innenkoordinaten und mehrere äußere Funktionen. Die damals berichteten Treffer sind eine eigene Versuchsreihe. Aufgabennamen, Referenzformeln und externe Zielwerte gehören nicht zur Auswahl der Kandidaten.

## Öffentliche Messung

| Trainingsziehung | Reguläre Auswahl von 240 | Relative Auswahl von 240 | Algebraische Identitäten der relativen Auswahl auf 111 Transform-Aufgaben |
|---|---:|---:|---:|
| 41871 | 184 → 187 | 190 → 192 | 22 → 17 |
| 121 | 181 → 186 | 187 → 191 | 17 → 15 |
| 2025 | 177 → 181 | 183 → 187 | 20 → 17 |
| 777 | 185 → 189 | 187 → 191 | 26 → 24 |

Auf allen vier Ziehungen bestehen 180 Aufgaben mit der relativen Auswahl gegenüber vorher 175. Alle bisherigen numerischen Treffer dieser Auswahl bleiben bei der jeweils gleichen Trainingsziehung erhalten. Bei der regulären Wahl geht in der Hauptziehung `po25` verloren. Über alle 2.952 einzelnen Entscheidungen für Prüfbereich und Auswahlverfahren wechseln 31 auf bestanden und eine auf nicht bestanden. Die beiden Transform-Varianten `I.24.6_1_1` und `I.24.6_2_1` gehören zur selben physikalischen Ausgangsgleichung. Die Suche bestimmt eine Wurzel über einem Quotienten und einem quadrierten Produkt. In beiden Fällen beträgt die maximale relative Abweichung der Hauptziehung 0,01291 %. Die ausgegebenen Koeffizienten weichen messbar von der algebraisch proportionalen Form ab. Mehr bestandene numerische Aufgaben gehen in diesem Profil mit weniger exakt bestätigten Gleichungen einher. Die Option ist für die gezielte Vorhersagesuche zuschaltbar. [Ergebnisse für alle 960 Aufgaben-Ziehungs-Paare einschließlich Formeln und algebraischer Einordnung](composed-coordinate-laws/llm-srbench.tsv)

Im Hauptlauf wächst der vollständige Kandidatenbestand von 89.350 auf 91.377. In 200 statt 198 Aufgaben enthält er mindestens eine erfolgreiche Formel. Die beiden hinzugewonnenen Umstellungen gehören zu `I.24.6`. Bei acht der 200 Aufgaben wählt der relative Selektor einen anderen Kandidaten. Im gepaarten Lauf mit wechselnder Reihenfolge beträgt die summierte Zeit der Modellsuchen 121,81 s und 121,69 s. Die Messung an einem parallelen Arbeitsplatz reicht für eine Aussage über kleine Laufzeitunterschiede nicht aus. [Bestand je Aufgabe und Laufzeiten](composed-coordinate-laws/candidate-pool.tsv)

## Reproduktion

Die SDK-Regression prüft eine von einer dritten Messgröße skalierte inverse Wurzel über dem Kosinus einer Summe, die bitgleiche Auswertung auf unabhängigen Punkten und die reelle Domäne einer negativen Wurzel. Der [öffentliche Vergleich](compositional-equation-discovery.md#reproduktion-mit-java-25) verwendet dieselbe fixierte LLM-SRBench-Datenrevision, dieselben vier Trainingsziehungen, dieselbe Prüfschwelle von höchstens 10 % relativer Abweichung an jedem externen Punkt und dieselben beiden Modellwahlen. Für Synth muss dieselbe ausgewählte Formel zusätzlich außerhalb des Trainingsbereichs bestehen. Die Auswahl wird vor den externen Prüfwerten festgeschrieben.

Die Implementierung wurde vor der externen Auswertung festgeschrieben. Das [SHA-256-Manifest](composed-coordinate-laws/source.sha256) bindet die drei Dateien mit den Suchentscheidungen. Alle 444 ausgewählten Transform-Formeln wurden zusätzlich in einem vollständigen separaten Durchlauf des symbolischen Prüfers kontrolliert.

Die Profile im vorhandenen Maven-Versuch heißen `modulated` (Vergleichsstand) und `coordinate` (mit der zusätzlichen Suche). Mit Java 25 aus dem Projektstamm ausführen.

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ComposedCoordinateDomainTest,ComposedCoordinateDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false

mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false "-DscientificExpressionData=$PWD/target/draw-41871" \
  -DscientificExpressionBaseline=modulated -DscientificExpressionProfile=coordinate \
  "-DscientificExpressionOutput=$PWD/target/coordinate-pool"
```

Für die relative und reguläre Auswahl in allen vier Trainingsziehungen `ScientificPairedComparisonTest` mit `-DscientificPairedProfile=coordinate` nach der verlinkten Anleitung ausführen. Die symbolische Prüfung verwendet `scripts/audit-scientific-comparison.py` auf den ausgewählten Transform-Ausdrücken.

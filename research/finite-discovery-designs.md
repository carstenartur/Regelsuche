# Messpläne, Codes und lokale Prüfungen aus endlichen Katalogen

Die Beispiele übertragen Fragestellungen aus fünf Manuskriptfamilien auf endliche, vom Aufrufer festgelegte Modelle. Die Java-Verfahren berechnen ihre Ergebnisse aus den Eingaben. Die Sätze der Manuskripte gehen nicht als Annahmen in die Rechnungen ein. Die Themen sind binäre Spektren, inverse Randmessungen, Löschspuren, Einbettungen der Edit-Distanz und lokale Konsistenz. [Familien 076, 365, 122, 099 und 177 im Manuskriptkatalog](https://github.com/openai/math/blob/main/CONTENTS.md)

## Optik und elektrische Diagnose

`MeasurementDesign` erhält eine Tabelle möglicher physischer Zustände, ihrer Zielklassen, einer fehlerfrei bekannten Vorbeobachtung und rationaler Messwerte. Beobachtet man nur die Spalten aus einer Menge S, ist der garantierte Abstand das Minimum des größten Koordinatenunterschieds über alle Paare mit gleicher Vorbeobachtung und verschiedenen Zielklassen. Mehrere mögliche Orientierungen desselben Objekts können daher mehrere Zeilen belegen. Wenn schon die Vorbeobachtung alle Zielklassen trennt, reicht der leere Plan und das Minimum über Paare bleibt leer.

Die Suche kann bei einem festen ganzzahligen Kostenlimit den garantierten Abstand maximieren oder den billigsten robusten Plan ermitteln. Im ersten Fall entscheiden bei gleichem Abstand die Kosten, im zweiten bei gleichen zulässigen Kosten der Abstand. Für einen unabhängigen absoluten Messfehler bis einschließlich ε je Koordinate muss der Abstand strikt größer als 2ε sein. Bei Gleichheit können sich zwei zulässige Messintervalle berühren. Fehlt innerhalb des Kostenlimits ein robuster Plan, liefert die erschöpfte Suche den besten erreichten Abstand. Ein zusätzlich ausgegebenes ununterscheidbares Paar bleibt selbst mit *allen* angebotenen Sonden mehrdeutig. Bloß zu niedrige Kosten reichen für diese stärkere Aussage nicht aus.

`MeasurementDesignVerifier` baut die Messwerte aus der Quelle auf, berechnet die Abstände erneut und prüft konkurrierende Teilmengen in einer anderen Reihenfolge. `compatibleClasses` gibt zu einer tatsächlichen Beobachtung alle mit den Fehlergrenzen verträglichen Zielklassen zurück. Für die gewichtete Greedy-Referenz entscheidet die Zahl der neu getrennten Paare je zusätzlicher Kosteneinheit.

### Binäre Phasenmasken

`OpticalMaskDesign` nimmt alle Wörter vorgegebener Länge oder einen expliziten Katalog physischer Wörter. Eine unveränderte Messung liefert die vollständige aperiodische Autokorrelation. Jede zusätzliche Sonde kehrt die Vorzeichen an den gesetzten Maskenbits um und liefert das Quadrat der Summe aller Zeichen. Bit null bezeichnet die erste Position. Globales Vorzeichen und Umkehrung bezeichnen dieselbe Zielklasse. Nur das globale Vorzeichen lässt sich auch vor der maskierten Messung stets herauskürzen. Beim expliziten Katalog gibt der Aufrufer die möglichen Orientierungen an.

| Länge | Ergebnis bei erlaubten Einzelmasken |
|---|---|
| 9 | Ein Zusatzwert genügt. Die erste Position trennt alle vier kollidierenden Paare nach Fixierung des globalen Vorzeichens. |
| 10 und 11 | Alle Zielklassen sind bereits durch die Vorbeobachtung unterschieden. |
| 12 | Eine Einzelmaske trennt höchstens 24 der 32 kollidierenden Paare. Masken an Position 1 und 6 trennen alle. Der kleinste Abstand dieses Plans beträgt 16. |

Bei Länge 9 und 12 findet auch die Greedy-Referenz einen billigsten Plan. Die erschöpfende Rechnung liefert zusätzlich die Untergrenze. Auf einer unabhängigen Messwerttabelle mit sechs zu trennenden Paaren wählt Greedy drei Sonden, während zwei genügen. Eine optische Gegenprobe zeigt, wann sich eine andere Art von Messung lohnt. Für x = +---++-++ und y = +--+---++ besitzen die 18er-Wörter (x,−x) und (y,−y) dasselbe Ausgangsspektrum. Jede Einzelmaske liefert bei beiden Wörtern 4. Eine Maske, die Position 1 und 4 gleichzeitig umkehrt, liefert bei den angegebenen Orientierungen 0 bzw. 16. Der letzte Vergleich betrifft genau diesen Zweierkatalog. Die Modellleistung beschreibt den maskierten Gleichanteil eines idealen binären Signals. [Bekannte Binärfolgen gleicher Autokorrelation](https://arxiv.org/abs/2308.07467)

### Optimaler Messplan für jede gerade Länge

Für ein *balanciertes* Wort ist die Summe aller Zeichen null. Nach dem gleichzeitigen Umkehren von Position i und j beträgt die gemessene Leistung 4(xᵢ+xⱼ)², also 16 bei gleichen und 0 bei verschiedenen Vorzeichen. Hier sind die Positionen beschriftet und nur das globale Vorzeichen ist beliebig. Dieser Versuch verwendet ausschließlich die gewählten Paarmessungen.

Für jede gerade Länge n ab zwei genügen **n−2 Messungen**. Man verbindet Position eins mit den Positionen zwei bis n−1. Die Messwerte legen diese n−1 Vorzeichen relativ zum ersten fest. Weil das Wort balanciert ist, steht auch das letzte Vorzeichen fest. Für n = 2 genügt bereits die bekannte Balance.

Die Untergrenze liefert für jede billigere Wahl ein konkretes ununterscheidbares Wortpaar. Dazu behandelt man die gewählten Positionspaare als Graphkanten. Innerhalb jeder Zusammenhangskomponente verraten die Messwerte alle relativen Vorzeichen. Bei weniger als n−2 Kanten bleiben mindestens drei Komponenten. Darunter gibt es eine nichtleere echte Vereinigung gerader Größe, entweder eine gerade Komponente oder zwei ungerade. Auch die übrigen Positionen sind von gerader Anzahl. Man wählt die Vorzeichen auf beiden Teilen getrennt balanciert und kehrt dann die ganze Vereinigung um. Beide Wörter bleiben balanciert, liefern auf jeder Kante dasselbe Ergebnis und unterscheiden sich über ein globales Vorzeichen hinaus.

Allgemeiner identifiziert ein beliebiger Messgraph *alle* balancierten Wörter genau dann, wenn er zusammenhängt oder genau zwei ungerade Komponenten hat. Im zweiten Fall sind beide Komponentensummen ungleich null, sodass die Balance ihr relatives Vorzeichen erzwingt. Bei zwei geraden Komponenten gilt die Gegenkonstruktion oben ebenfalls. `BalancedPairMasks` klassifiziert vorgegebene Pläne, konstruiert bei Mehrdeutigkeit das Wortpaar und decodiert die Messwerte universell identifizierender Pläne. Die Tests vergleichen alle 64 Messgraphen auf vier beschrifteten Positionen mit direkt berechneten Leistungen. Bei 10.000 Positionen rekonstruiert der Decoder ein Wort aus 9.998 Messwerten. Nach Wegnahme einer Messung erzeugt er zwei balancierte Wörter, deren 9.997 Messwerte übereinstimmen. Wer das vollständige Ausgangsspektrum zusätzlich kennt, hat mehr Information. Für diesen anderen Versuch gilt die hier bewiesene Untergrenze nicht automatisch.

### Widerstandsnetzwerke

`ResistorDiagnosisDesign` berechnet effektive Widerstände zwischen zugänglichen Klemmen. Andere Klemmen bleiben bei dieser Messung offen. Jede Hypothese ist ein zusammenhängendes Netzwerk mit positiven rationalen Widerständen. Die geerdete Leitwertmatrix liefert Potentiale für alle Einspeisungen. Ein separater Durchlauf prüft Ohmsches Gesetz und Strombilanz an sämtlichen Knoten. Der Aufrufer kann auch Szenarien mit mehreren geänderten Komponenten oder verschiedenen inneren Schaltungen liefern.

Im Brückenbeispiel haben AC, CB, AD, DB und CD jeweils 1 Ω. Verglichen werden der Sollzustand und die fünf Möglichkeiten, genau ein Bauteil auf 2 Ω zu verändern. Jede Klemmenmessung kostet eins.

| Messungen | Bester garantierter Abstand |
|---|---|
| Eine | 0 Ω |
| Zwei, etwa AC und BC | 1/24 Ω |
| Drei, etwa AC, BC und CD | 1/11 Ω |

Bei ε = 0,03 Ω sind drei Messungen nötig und hinreichend. Die Greedy-Referenz benötigt ebenfalls drei. Zur Negativkontrolle dienen ein Stern mit drei 1-Ω-Armen und ein Dreieck mit drei 3-Ω-Kanten. Alle drei von außen messbaren Widerstände betragen in beiden Zuständen exakt 2 Ω. Die Fehlergarantie gilt für die Messwerte und die angegebenen Bauteilwerte. Fertigungstoleranzen über ein kontinuierliches Bauteilintervall benötigen eine eigene Modellierung.

## Löschkanal und Synchronisation

`DeletionChannelDesign` nimmt einen Katalog gleich langer Wörter, die Codebuchgröße und eine rationale, für alle Zeichen identische Löschwahrscheinlichkeit. Symbole verschwinden unabhängig, ihre Positionen gehen verloren. Zur Bewertung zählt auch die leere Spur. Bei gleichwahrscheinlichen Quellen ist die optimale Trefferwahrscheinlichkeit aus einer Spur die Summe der jeweils größten bedingten Spurwahrscheinlichkeiten geteilt durch die Codebuchgröße. Die Distanzvergleiche werden bei Gleichstand durch den jeweils besten MAP-Wert entschieden. `DeletionChannelReplay` kann die Güte eines vorgelegten Codebuchs durch direkte Enumeration der Löschmasken prüfen.

Ein Symbol des Löschkanals ist eine Java-UTF-16-Codeeinheit.

Für die zwanzig binären Sechserwörter mit drei Einsen, vier Sendewörtern und Löschwahrscheinlichkeit ½ ergeben alle 4.845 Codebücher zusammen folgende Optima.

| Auswahlregel | Erfolg aus einer Spur |
|---|---:|
| Maximale kleinste Hamming-Distanz, bestes der 30 punktgleichen Codebücher | 148/256 |
| Maximale kleinste Einfüge-/Löschdistanz, bestes der 79 punktgleichen Codebücher | 157/256 |
| Direkte Optimierung der Trefferwahrscheinlichkeit | 159/256 |

Der Vorteil gegenüber der stärkeren Referenz beträgt 2/256 oder rund 0,78 Prozentpunkte. `SynchronizationMarkerSearch` optimiert eine andere Größe, die kleinste Totalvariationsdistanz zweier Spurverteilungen. Ein neues, ebenfalls löschbares Zeichen wird in jedes Quellwort an derselben Position eingefügt. Bei allen 64 binären Sechserwörtern verbessert die Marke nach Zeichen drei den Wert von 5/32 auf 27/128. Bei vier Wörtern mit variablem zweistelligem Anfang und vier festen Nullen liefert die Marke nach dem ersten Zeichen 27/64 gegenüber 1/4 ohne Marke.

## Edit-Distanz und Manhattan-Index

`EditMetricEmbedding` verwendet die Levenshtein-Distanz bei Kosten eins für Einfügen, Löschen und Ersetzen eines Unicode-Codepunkts. Für m verschiedene Wörter genügen alle 2^(m−1)−1 nichtleeren Schnitte bis auf Komplement. Ein nichtnegatives Gewicht je Schnitt definiert einen Manhattan-Abstand. Ein rationales lineares Programm minimiert D unter den paarweisen Bedingungen d ≤ d₁ ≤ D·d. Der Prüfer kontrolliert die gelieferten Gewichte und die duale Schranke direkt an allen Paaren und Schnitten. Die Endlichkeit des Katalogs reicht aus, um das Optimum über jede Manhattan-Dimension zu prüfen.

Für {0, 11, 010, 01, 10} beträgt D genau 4/3. Eine unabhängige Konstruktion mit neun gleich gewichteten Schnitten erhält denselben Wert. Bei einer Wortkette ist D = 1. Der geprüfte `EditMetricIndex` kann ganze Edit-Radiusabfragen exakt beantworten. Er nutzt die Ganzzahligkeit der Edit-Distanz und prüft verbleibende Paare mit der üblichen Edit-Rechnung. Fremde Suchwörter werden durch einen vollständigen Edit-Vergleich beantwortet. Auf dem Fünferkatalog stimmen alle zwanzig Abfragen mit den Radien 0 bis 3 mit einer direkten Suche überein. Der Indexaufbau ist exponentiell in der Kataloggröße. Die Versuche messen keinen Laufzeitgewinn.

Die zusätzliche Suche `EditObstructionSearch.smallest` isoliert kleinste Gegenbeispiele zu einer vorgegebenen Verzerrungsschranke. Im Sechserkatalog {0, 11, 010, 01, 10, abc} isoliert sie bei Schranke 1 die fünf Binärwörter. Der Prüfer bestätigt die Überschreitung und alle 15 Teilkataloge der Größe vier. Da eine zulässige Einbettung auf jeder Teilmenge zulässig bleibt, schließt dies auch kleinere Gegenbeispiele aus. Für wiederholte interne Radiusabfragen wäre eine gespeicherte paarweise Edit-Tabelle ein weiterer naheliegender Laufzeit- und Speichervergleich.

## Konsistenz in Sensornetzen

`SensorCheckDesign` nimmt einen ungerichteten Graphen mit binären relativen Orientierungen auf den Kanten. Eine Belegung ist konsistent, wenn jede Kante die XOR-Differenz zweier Knotenlabels trägt. Erlaubte Dreieckstests, die Anzahl auszuwählender Tests und eine Obergrenze je Knoten gehören zur Eingabe. Für jede inkonsistente Belegung bewertet die Suche den Anteil verletzter Tests geteilt durch den kleinsten zu reparierenden Kantenanteil. Sie maximiert die schlechteste dieser Zahlen. Das Verhältnis kann größer als eins sein. Ein Wert null bezeichnet eine unentdeckte Inkonsistenz.

Bei fünf vollständig verbundenen Sensoren gibt es 1.024 Kantenbelegungen und zehn Dreiecke. Alle zehn erreichen 5/3. Unter 210 Entwürfen mit sechs Tests erreichen genau fünf ebenfalls 5/3, bei 85 Entwürfen ist der Wert null. Alle 252 Entwürfe mit fünf Tests lassen mindestens eine Inkonsistenz durch. Dürfen bei sechs Tests an jedem Knoten höchstens fünf zusammentreffen, bleiben 205 Entwürfe und der beste Wert fällt auf 5/6. Der separate Prüfer rekonstruiert die zulässigen Kantenbelegungen aus den Knotenlabels und prüft das Histogramm und den schlechtesten belegten Fall. Die Garantie betrifft die gleichverteilte Auswahl eines einzelnen lokalen Checks.

## Reproduktion mit Java 25

Vom Repository-Stamm aus:

```sh
mvn -pl regelsuche-optimization-sdk -am -Dsurefire.failIfNoSpecifiedTests=false \
  '-Dtest=Measurement*Test,BalancedPairMasksTest,OpticalMaskDesignTest,ResistorDiagnosisDesignTest,DeletionChannelDesignTest,EditMetric*Test,SensorCheckDesignTest,ExactDesignSdkTest' test
mvn -pl regelsuche-optimization-sdk -am install
mvn -f examples/external-consumers/checked-math-java25/pom.xml verify
```

Anwender können die Beispiele auch einzeln als `example.FiniteDiscoveryDesigns` starten. Der SDK-Einstieg ist `de.regelsuche.sdk.optimization.design.ExactDesignSdk`. Der externe SDK-Consumer nutzt wegen der bestehenden Obergrenze von 1.024 Kandidaten einen kleineren Löschkanalkatalog mit 210 Vierer-Codebüchern. Der oben angegebene Kern-Test prüft alle 4.845. Der SDK-Einstieg reicht die Ressourcen- und Abbruchgrenzen des Aufrufers weiter. Die Belege betreffen die jeweils dokumentierten Quellen und Suchräume. Zusätzliche Masken, andere Kanalmodelle oder neue Prüfregeln verändern den Suchraum und damit möglicherweise das Optimum.

Die ausführbaren Anwendungen für Laufzeitmessungen, Fiji-Bilder, gekoppelte Audio-/Lichtmarker und photometrische Beleuchtungspläne stehen in [Messversuche mit Audio Analyzer, Fiji, Photographer und Fresnel](measurement-applications.md).

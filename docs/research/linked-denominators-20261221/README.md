# Regelsuche · Abhängige Nenner und die Rekonstruktion einer Modulationsfunktion

21. Dezember 2026 · Lokale Java-25-Erweiterung auf dem Stand mit freien Skalen und rekursiven Nennern

**Entscheidung** Die Nennersuche bleibt optional. Ihr Nutzen zeigt sich in gezielten Strukturtests. Bei den bisherigen 672 Aufgaben ändert sich keine ausgewählte Formel. Für gleichmäßig abgetastete Schwingungen ist die Kombination aus lokaler Spektralanalyse, Phasenmessung und expliziter Anpassung der Modulationsfunktion aussichtsreich. Ein Vorteil allein durch rekursive Teilung ist nicht nachgewiesen.

## 1. Abhängige Nenner

| Gruppe | Referenz | Mit abhängigen Nennern | Gewinne | Verluste |
|---|---:|---:|---:|---:|
| Historische Problemfälle | 20/444 | 20/444 | 0 | 0 |
| Frühere unabhängige Aufgaben | 163/228 | 163/228 | 0 | 0 |
| Neue Strukturtests | 9/48 | 34/48 | 25 | 0 |

Die 228 Vergleichsaufgaben umfassen vier frühere Gruppen mit 80, 40, 48 und 48 Aufgaben sowie zwölf Bestätigungsaufgaben. Die 444 historischen Problemfälle sind eine gezielt schwierige Teilmenge. Sie repräsentieren keinen vollständigen Wettbewerb.

### Was die Suche tatsächlich gefunden hat

Die neue Stufe liefert für 66 historische Aufgaben einen zusätzlichen Vorschlag. Nur bei syneq_1142 besteht der neue Rohvorschlag die externe Prüfung. Die Rangliste enthielt dort schon vorher mindestens eine passende Formel. Der gewählte Ausdruck verfehlt weiterhin 49 Prüfpunkte. Insgesamt haben 21 Ranglisten mindestens einen passenden Eintrag. Bei 423 fehlt er. Der Median des relativen Normfehlers bleibt bei 0,02032 und das 95. Perzentil bei 11,17. Es bleiben 862 nicht endliche Einzelprognosen.

Die Generierung kostet historisch 7.046.601.619 statt 6.898.744.531 Einheiten (+2,14 %). Die Anpassung kostet 935.332.697 statt 915.120.425 Knotenbesuche (+2,21 %). Die Randprüfung benötigt unverändert 56.041 zusätzliche Vorhersagen. Die gleiche Obergrenze ist kein Nachweis gleicher tatsächlicher Rechenzeit.

### Wie die Suche die Nenner verbindet

Der Aufruf `AdaptivePortfolio.linked(Learn.load(), Train.load())` ergänzt das bisherige Portfolio nach Grammatik, gemeinsamen Gleichungssystemen, inverser Suche und den beiden älteren Quotientenstufen. Die vorhandene Validierung über alle bewertbaren Modelle und die anschließende Randprüfung bleiben erhalten.

Die Suche bildet u aus einer Koordinate, ihrer Wurzel, ihrem Logarithmus, Sinus, Kosinus oder Exponentialwert und optional der Verschiebung um eins. Sie berechnet pro Zeile r = 1/u und q = 1/(v + r). Diese Werte werden in den Spalten des Gleichungssystems wiederverwendet. Für a + br + cq + ds kann s gleich rq, 1/(u + q), 1/(w + r) oder 1/(w + q) sein. Ein weiterer Ansatz schätzt (a + br + cv + drv)/(1 + er + fv) gemeinsam mit den Spalten −yr und −yv. Die Abhängigkeiten bilden einen azyklischen Graphen. Der exportierte Ausdruck darf wiederholte Teilbäume enthalten.

Ein QR-System auf bis zu 24 verteilten Anpassungszeilen bestimmt höchstens zwölf Finalisten. Sie werden im verbleibenden Budget erneut auf sämtlichen Anpassungszeilen geschätzt und in der ursprünglichen Bruchform geprüft. Feste inverse Potenzen speichern die Kehrwerte, damit der Standardfitter den Zähler eins nicht als freien Parameter zählt. Nullstellen, Rangverlust und nicht endliche Werte können zum Ausschluss führen. Der endliche Katalog deckt keine beliebigen rationalen Ausdrücke ab.

### Neue unabhängige Ziehungen

| Gruppe | Referenz | Mit abhängigen Nennern | Gewinne | Verluste |
|---|---:|---:|---:|---:|
| Freier äußerer Bruch | 6/6 | 6/6 | 0 | 0 |
| Kehrwertkette mit Produkt | 3/6 | 6/6 | 3 | 0 |
| Rückgriff auf ersten Term | 0/6 | 6/6 | 6 | 0 |
| Zwei Zweige | 0/6 | 6/6 | 6 | 0 |
| Drei Stufen | 0/6 | 6/6 | 6 | 0 |
| Logarithmus in der ersten Stufe | 0/6 | 4/6 | 4 | 0 |
| Trainingsrauschen | 0/6 | 0/6 | 0 | 0 |
| Zusätzlicher Sinus | 0/6 | 0/6 | 0 | 0 |

Die acht Familien verwenden je sechs zufällige Parametersätze und vertauschte Spalten. Je Aufgabe gibt es 108 Trainings- und 144 externe Werte. Eine der drei Koordinaten wechselt aus dem Bereich 0,35 bis 1,35 in den Bereich 1,48 bis 2,1. Das Rauschen betrifft nur das Training. Die Strukturtests wurden während der Entwicklung genutzt. Bei den ersten Versuchen wurden Probleme mit veränderlichen QR-Arbeitsfeldern und der Anzahl freier Parameter erkannt und korrigiert. Diese Gruppen zeigen die technische Reichweite und sind kein verblindeter Generalisierungstest.

### Budget und Wiederholung

Beide Varianten haben je Aufgabe 20 Millionen Generierungseinheiten, 20 Millionen Knotenbesuche zur Anpassung, 768 Kandidaten, 63 Knoten und zwölf freie Parameter pro Formel sowie eine kooperative Suchfrist von 30 Sekunden. Die neue Stufe verwendet bis zu 1,6 Millionen bisher freie Generierungseinheiten. Eine Reserve von 100.000 bleibt unberührt. Die nachgeschaltete Intervallprüfung hat separat höchstens 100.000 Vorhersagen. Der Prüfwert muss an jedem externen Punkt endlich sein und um höchstens 10⁻⁸ + 10⁻⁶ · |y| abweichen.

Die Referenzwerte der 672 bisherigen Aufgaben stammen aus dem archivierten Vorgängerstand. Beide Varianten wurden auf allen 48 neuen Aufgaben gerechnet. Der Vergleich prüft pro Aufgabe die exakte Übereinstimmung der bisherigen Generierungskosten nach Abzug der Erweiterung. Die alte und neue Auswahl wird erst nach Abschluss an externen Werten gemessen. Ein historischer Lauf und ein Lauf der neuen Referenzgruppe mussten bei unveränderten Obergrenzen wiederholt werden. Beide abgebrochenen Einzelversuche sind in den Summen nicht enthalten. Die Summen enthalten die abgeschlossenen Durchläufe. Sieben Wiederholungen mit den Maven-Klassen stimmen in allen Feldern außer der Laufzeit überein.

## 2. Die Modulationsfunktion selbst

Für ein reelles Signal y(t) = A(t) cos(φ(t)) gilt f(t) = φ′(t)/(2π). Bei kalibrierter Frequenzmodulation gilt f(t) = f₀ + k m(t). Die gesuchte Modulationsfunktion ist deshalb m(t) = (f(t) − f₀)/k. Ohne kalibrierten Träger und Empfindlichkeit bleiben Verschiebung und Skalierung unbestimmt. Das Programm schätzt zunächst f(t) direkt aus den Messwerten. Die Kalibrierung erhält es erst bei der Umrechnung.

```java
var fit = ModulationLawSearch.estimate(samples, 128.0, ModulationLawSearch.Method.COMBINED);
var law = fit.law();
double m = law.modulation(4.25, carrierHz, sensitivityHzPerUnit);
var frequencyFormula = law.formula();
```

Der Java-Aufruf ist für 256, 512 oder 1024 gleichmäßig abgetastete reelle Messwerte vorgesehen. Zeit null ist der erste Messwert. Die Funktion ist separat im mathematischen Kern verfügbar. Sie wird bei den 444 historischen Aufgaben nicht automatisch auf beliebige Eingabespalten angewendet. Die vorhandene Klasse LocalFrequencyRidges verwendet lokale Periodogramme, Nulldurchgänge und polynomial modellierte Phasen. Der frühere Projektversuch dazu ist im [Modulationsprotokoll](https://github.com/carstenartur/Regelsuche/blob/4e53c8a4225cc3dde4d606b205854eff1347a28b/docs/research/scientific-capabilities/modulation/README.md) dokumentiert. Die hier verwendete Zielgröße ist neu.

### Rekursive Bisektion

Die FFT-Variante startet mit dem ganzen Zeitintervall und berechnet Hann-gefensterte Spektren. Der stärkste positive Frequenzwert wird mit den beiden Nachbarwerten logarithmisch-parabolisch interpoliert. Die Suche halbiert das Intervall rekursiv. Bei weniger als drei erwarteten Trägerschwingungen, zu kurzen Teilfeldern oder vier Teilungsebenen endet der Abstieg. Ab der dritten Ebene können zwei Kinder bei geringer Variation wieder durch den Elternwert ersetzt werden.

Die Phasenvariante bildet das analytische Signal über eine Hilbert-Transformation. Aus der Winkeländerung benachbarter komplexer Werte erhält sie die Momentanfrequenz. Sie vergleicht links, rechts und im Elternintervall die lokale Steigung und Krümmung und teilt bis auf acht Messwerte oder sechs Ebenen. Damit lässt sich eine Änderung verfolgen, obwohl ein so kurzes Fenster zu wenige Trägerperioden für eine verlässliche Spektralspitze enthält.

An die Messpunkte passt die Suche konstante, lineare, quadratische, exponentielle und periodische Frequenzgesetze an. Bei Bedarf schätzt sie zwei Modulationstöne gemeinsam. Das sind zwei Anteile derselben Modulationsfunktion auf einem Träger. Die Auswahl berücksichtigt Anpassungsfehler und Parameterzahl. Eine analytische Integration liefert die Phase. Ein weiterer Fit vergleicht die rekonstruierte Schwingung mit dem beobachteten Signal. Die kombinierten Verfahren wählen damit unter drei Modellen ausschließlich anhand des Trainingssignals.

### Ergebnisse für die Vorhersage von m(t)

Jede Serie enthält 108 Signale aus neun Familien mit je zwölf Ziehungen. Die beiden ersten Serien dienten der Entwicklung und Gegenprüfung. Die dritte Serie verwendet einen weiteren Zufallsstart nach Festlegung der beiden kombinierten Varianten. Die Familien und Parameterbereiche bleiben gleich. Die ersten vier Sekunden mit 512 Messwerten bei 128 Hz dienen der Schätzung. Die folgende Sekunde mit 128 Werten bleibt für die Prüfung zurück. Ein Treffer verlangt einen quadratischen Mittelwertfehler nach Wurzelziehen von höchstens 0,1 in Einheiten von m(t). Das ist eine für diesen Versuch gewählte Schwelle und keine symbolische Gleichheitsprüfung.

| Verfahren | Serie 1 | Serie 2 | Serie 3 | Median RMSE in Serie 3 | Median FFT-Anzahl |
|---|---:|---:|---:|---:|---:|
| FFT-Bisektion | 71 | 73 | 72 | 0,02484 | 31 |
| Überlappende FFT, 64 Werte | 63 | 66 | 63 | 0,0708 | 31 |
| Lokale Phase, 32 Werte | 72 | 72 | 72 | 0,03494 | 2 |
| FFT-Bisektion mit Phasenkorrektur | 71 | 71 | 71 | 0,03984 | 33 |
| Überlappende FFT, 32 Werte | 74 | 75 | 72 | 0,0209 | 31 |
| Rekursive Phase, ein Ton | 75 | 75 | 79 | 0,02113 | 2 |
| Rekursive Phase, bis zwei Töne | 87 | 87 | 91 | 0,01371 | 2 |
| Feste Phasenfenster, bis zwei Töne | 88 | 88 | 92 | 0,01588 | 2 |
| Rekursive Kombination | 95 | 94 | 96 | 0,007901 | 64 |
| Feste Kombination | 97 | 96 | 96 | 0,00724 | 64 |

Die feste Kombination verwendet zwei überlappende FFT-Fensterbreiten und feste kurze Phasenfenster. Die rekursive Kombination verwendet FFT-Bisektion, kurze überlappende FFT und rekursive Phasenfenster. Beide benötigen hier 64 Transformationen der Länge 512 einschließlich der Hilbert-Verarbeitung. Die nichtlinearen Anpassungen und die Zahl der lokalen Messpunkte können unterschiedlich aufwendig sein. Dieser Vergleich ist unabhängig vom Generierungsbudget der Nennersuche.

**Beispiel für die Grenze der FFT-Bisektion** Bei der ersten schnellen Modulation in Serie 3 stimmt der Modulationston von 2,4526 Hz mit der rekursiven Kombination bis auf rund 0,001 Hz überein. Aus 16 FFT-Teilfenstern in vier Sekunden erhält man nur vier Frequenzschätzungen pro Sekunde. Eine Änderung oberhalb von 2 Hz kann dabei als langsamere Schwingung erscheinen. Die reine Bisektion liefert hier rund 1,547 Hz. Die Abweichung von m(t) im Prüfintervall fällt mit der Kombination von 0,893 auf 0,0108.

In Serie 3 lösen beide Kombinationen alle 96 Fälle ohne zweiten Träger und keinen der zwölf Fälle mit zweitem Träger. Diese gezielte Mischung überlagert den gesuchten Träger mit einem um 4 Hz versetzten Ton mit Amplitude 0,85. Das nächste Experiment sollte mehrere Trägerspuren trennen und erst danach pro Spur die Phase verfolgen. Bei unregelmäßigen Messzeiten ist zusätzlich ein Verfahren nötig, das die echten Zeitpunkte berücksichtigt.

### Physikalische Vorbilder und Literatur

- [Analog Devices zur Phasenregelschleife](https://www.analog.com/en/resources/technical-articles/driving-the-vco-hi-volt-pll-freq-synth-circuit.html) beschreibt Phasendetektor und nachgeführten Oszillator. Seine Stellgröße kann nach Kalibrierung den Frequenzhub abbilden. Eine solche Regelschleife wurde hier nicht mitgemessen.
- [Liquid-DSP zur FM-Demodulation](https://www.liquidsdr.org/doc/freqmodem/) beschreibt die Phasendifferenz benachbarter komplexer Messwerte.
- [SciPy zur Hilbert-Transformation](https://docs.scipy.org/doc/scipy/reference/generated/scipy.signal.hilbert.html) und [MathWorks zur Voraussetzung eines einzelnen Signalanteils](https://www.mathworks.com/help/signal/ug/hilbert-transform.html) erläutern die Schätzung der Momentanfrequenz.
- [Adaptive Kurzzeit-Fouriertransformation und Synchrosqueezing](https://arxiv.org/abs/1812.11292) liefert einen Ansatz zur Trennung zeitlich veränderlicher Komponenten. Ein Vorteil dieser Methode für Regelsuche ist noch offen.

## Reproduktion

Der lokale Java-25-Lauf umfasst 193 bestandene Tests. Der Folgepatch setzt den Stand mit freien Skalen und rekursiven Nennern voraus. Das private Archiv enthält in komplett.patch alle fünf lokalen Entwicklungsschritte für Commit 4e53c8a4225cc3dde4d606b205854eff1347a28b aus [PR #1774](https://github.com/carstenartur/Regelsuche/pull/1774). Die vollständige CI und eine Wettbewerbseinreichung wurden nicht gestartet.

Nach dem Entpacken mit `sha256sum -c SHA256SUMS` prüfen. `python3 evaluate.py` reproduziert die Nennertabellen. `python3 fm_eval.py blind` reproduziert die dritte FM-Tabelle. Für den vollständigen Suchlauf in einer Kopie des Archivs nach Kompilierung der Java-Module `bash reproduce.sh /pfad/zum/checkout` ausführen. Die Einzelwerte stehen in pairs.tsv und blind-fm.tsv. Alle drei FM-Serien enthalten die Modellformeln und die Parameter der Referenzsignale.

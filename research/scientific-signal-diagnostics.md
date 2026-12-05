# Welche Bestandteile einer Formel verraten sich in den Messdaten?

Ein Polynom, eine Exponentialfunktion und eine periodische Funktion reagieren unterschiedlich darauf, dass man die Eingangsgröße verschiebt oder skaliert. Regelsuche kann solche Regelmäßigkeiten nutzen, um mit einer begrenzten Zahl gezielter Anpassungen zu konkurrierenden Formeln zu gelangen. Entscheidend ist, ob die jeweilige Formel auch andere Eingabebereiche und Messreihen erklärt.

## Wachstumsraten ohne bekannte Nulllinie

Für $f(x)=b+a\exp(kx)$ und äquidistante Eingabewerte gilt bei nichtverschwindendem Nenner

$$
\frac{f(x+2h)-f(x+h)}{f(x+h)-f(x)}=\exp(kh).
$$

Für $f(x)=b+a x^p$ und positive, geometrisch gestaffelte Eingabewerte erhält man analog

$$
\frac{f(q^2x)-f(qx)}{f(qx)-f(x)}=q^p.
$$

Beide Beziehungen entfernen den konstanten Untergrund $b$. Bei beliebig verteilten Eingabepunkten schätzt die optionale Java-Suche lokale Steigungen in fünf sortierten Fenstern. Der Verlauf der logarithmischen Steigungsbeträge liefert einen Startwert für die Formanpassung. Für das Potenzmodell wird die Eingangsachse zuvor logarithmiert. Für jede untersuchte Form schätzt der Kern die vorzeichenbehaftete Amplitude und den Untergrund in den ursprünglichen Zieleinheiten neu. Ein Gitter und eine anschließende eindimensionale Verfeinerung erlauben die Anpassung auch bei einem unbrauchbaren Startwert. Der Suchraum gilt je Koordinate und ist auf einen normierten Formparameter zwischen −32 und 32 begrenzt. Die Option verlangt mindestens 20 Anpassungsbeobachtungen und vier verschiedene Eingabewerte. Ein annähernd linearer Verlauf allein rechtfertigt keine zusätzliche Krümmung. [Mathematischer Kern](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/GrowthProfileSearch.java)

Ein kleiner Fehler auf einem schmalen Intervall kann zwischen diesen Gesetzen kaum unterscheiden. Im kontrollierten Beispiel $y=3-2\exp(0{,}9x)$ sehen beide Modelle nur Punkte nahe $x=1$. Bei $x=0{,}9907$ betragen ihre absoluten Fehler etwa $6{,}7\times10^{-16}$ und $1{,}8\times10^{-7}$. Die Potenzanpassung liefert einen Exponenten nahe 1,9. Bei $x=4$ lauten die beiden Vorhersagen −70,20 und −32,05. Für Aussagen über das Verhalten im Unendlichen braucht es Annahmen über die zulässigen Funktionen oder weitere Messungen. Auch bei bekannter Grenzordnung können kleinere Summanden verborgen bleiben. Beispielsweise haben $x^2$ und $x^2+e^{-x}$ für $x\to+\infty$ denselben führenden Term. [Kontrollversuch](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/GrowthProfileSearchTest.java)

## Schwingungen unter einem Trend

Eine FFT berechnet diskrete Fourierkoeffizienten. Für eine äquidistante Messreihe können deren Spitzen Frequenzen für eine weitere Anpassung vorschlagen. Ein Trend, das Messfenster, regelmäßige Lücken und eine nichtsinusförmige periodische Welle können ebenfalls Peaks und Oberwellen erzeugen. Auf unregelmäßigen Punkten kann man Sinus und Kosinus bei den tatsächlich beobachteten Koordinaten anpassen und für jede Frequenz die Verbesserung des Fehlers messen. Das ist der Grundgedanke eines Kleinste-Quadrate-Periodogramms. [VanderPlas, 2018](https://doi.org/10.3847/1538-4365/aab766) · [Zechmeister und Kürster, 2009](https://doi.org/10.1051/0004-6361:200811296)

Der vorhandene Kern schätzt bereits eine freie Frequenz nach Bereinigung um lineare Beiträge. Die neue Option passt einen quadratischen Trend in einer Koordinate an, untersucht die Residuen und prüft eine zweite Frequenz nach Abzug der ersten. Sie schätzt Frequenzen, Phasen und lineare Koeffizienten anschließend gemeinsam nach. Der Standardsieger kann weiterhin aus einer anderen Modellfamilie stammen. Die zusätzliche Spektralsuche verlangt mindestens 48 Anpassungspunkte, höchstens vier Eingangsgrößen und mindestens 24 verschiedene Koordinatenwerte. Der untersuchte Bereich liegt zwischen 1,5 und höchstens 16 Zyklen über der beobachteten Spanne. Zwei Kandidatenfrequenzen müssen mindestens einen Zyklus über diese Spanne auseinanderliegen. Das sind Budgets dieses Verfahrens. [Kern und Auflösungsgrenzen](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearch.java)

Im Kontrollversuch mit 192 unregelmäßigen Punkten überlagern sich ein quadratischer Trend und zwei Schwingungen mit Kreisfrequenzen 3,73 und 7,87. Bei 256 neuen Punkten in einem erweiterten Eingangsbereich sinkt der größte absolute Fehler des gewählten Modells von 2,342 auf rund $2\times10^{-14}$. Die Frequenzen werden in Radiant je ursprünglicher Eingabeeinheit ausgegeben. Ein gemessener Peak kann auch eine gedämpfte oder zeitlich veränderliche Schwingung annähern. Die Reichweite eines stationären Modells muss deshalb eigens geprüft werden. [Gleichung, Gegenproben und Aufruf des Suchkerns](../../regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/ResidualSpectrumSearchTest.java)

## Ein gemeinsames Prinzip für exakt abgetastete Folgen

Sei $E$ der Operator, der eine Folge um einen Schritt verschiebt. Ein Polynom in $n$ vom Grad $d$ wird von $(E-1)^{d+1}$ ausgelöscht, eine geometrische Folge $r^n$ von $E-r$. Für eine gedämpfte Sinusfolge $r^n\cos(n\theta+\phi)$ lautet der entsprechende Faktor $E^2-2r\cos(\theta)E+r^2$. Für eine Summe solcher Anteile annihiliert das Produkt der Faktoren die gesamte Folge. Aus genügend exakten, gleichmäßig abgetasteten Werten lässt sich unter einer passenden endlichen Modellannahme eine kurze lineare Rekurrenz bestimmen, deren charakteristisches Polynom die Anteile sichtbar macht. Bei Rauschen oder nahe beieinanderliegenden Frequenzen ist die numerische Stabilität eine eigene Aufgabe. Die Frequenz einer kontinuierlichen Schwingung bleibt auf einem regulären Raster nur bis auf Aliase bestimmbar. [Übersicht zu Prony-Verfahren](https://doi.org/10.1002/gamm.201410011)

Die ersten zwölf Werte von $n^2+2^n+\cos(\pi n/2)$ für $n=0,1,\ldots$ sind $2,3,7,17,33,57,99,177,321,593,1123,2169$. Die eindeutig passende Rekurrenz kleinster Ordnung bis sechs hat das charakteristische Polynom

$$
(z-1)^3(z-2)(z^2+1).
$$

Die dreifache Wurzel 1 weist auf ein Polynom vom Grad zwei hin. Die Wurzel 2 ergibt einen geometrisch wachsenden Anteil, die Wurzeln $i,-i$ eine Schwingung mit vier Abtastschritten pro Periode. Die ermittelten Koeffizienten sagen die nächsten 18 ganzzahligen Werte exakt voraus. Der neue SDK-Einstieg `RegelsucheDiscovery.discoverSequenceSpectrum(prefix, maximumOrder)` kombiniert die vorhandene exakte Rekurrenzsuche mit dem nativen rationalen Polynomfaktorisierer und dessen Prüfbericht. Die Vorhersage und die Zerlegung gelten für die betrachtete Rekurrenzklasse. Eine beliebige Fortsetzung nach dem letzten Messpunkt bleibt möglich. Der Einstieg akzeptiert ganzzahlige Präfixe und eine maximale Rekurrenzordnung von eins bis acht. [SDK-Kontrollversuch und unabhängige Faktorisierungsprüfung](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ExactSequenceSpectrumTest.java)

## Weitere prüfbare Signaturen

| Beobachtung | Vorgeschlagene Struktur | Gezielte Gegenprüfung |
|---|---|---|
| Endliche Differenzen konstanter Ordnung verschwinden | Polynom in einer gleichmäßig abgetasteten Variablen | Andere Schrittweite, neue Punkte und Stabilität bei Messfehlern |
| $f(qx)/f(x)$ nähert sich $q^p$ | Potenzartiges führendes Wachstum | Mehrere $q$ und größere Intervalle prüfen. Auch $x^p\log x$ kann dasselbe Grenzverhältnis haben. |
| Die Zunahme $f(qx)-f(x)$ bleibt bei festem $q>1$ annähernd konstant | Logarithmischer Anteil $a+b\log x$ | Mehrere Skalenfaktoren prüfen. Für eine Logarithmusfunktion beträgt die Zunahme jeweils $b\log q$. |
| Der Kehrwert wird in der Nähe eines Punktes annähernd linear und geht gegen null | Einfacher Pol eines rationalen Ausdrucks | Die geschätzte Pollage auf getrennten Eingabebereichen vergleichen. Ein einzelner großer Messwert ist mehrdeutig. |
| Eine Kurve nähert sich einem Plateau | Sättigung mit exponentieller oder potenzartiger Restgröße | Verschiedene plausible Plateaus einsetzen und Vorhersagen für spätere Messungen vergleichen |
| Frequenz oder Amplitude ändern sich über verschiedene Zeitfenster | Dämpfung, Modulation oder Frequenzdrift | Zeit-Frequenz-Analyse und Vorhersage eines ganzen späteren Fensters |
| $f(qx,qy)$ bleibt stabil, während sich beide Eingaben ändern | Abhängigkeit vom Verhältnis $x/y$ | Unabhängig veränderte Eingaben bei gleichem Verhältnis messen |
| Der Effekt einer Variable bleibt beim Variieren einer zweiten konstant | Additiv trennbare Beiträge | Die gemischte Differenz auf unabhängig variierten Rechtecken der Messpunkte prüfen |

Bei einer schrittweisen Gleichungssuche kann jede Signatur eine konkrete Erweiterung vorschlagen. Nach dem Hinzufügen eines Summanden werden alle Koeffizienten gemeinsam nachgeschätzt und die Residuen erneut untersucht. Bei einer regelmäßigen Frequenz mit systematisch abnehmender Amplitude kommt auch ein Produkt aus Hüllkurve und Schwingung infrage. Der Vergleich auf zurückgehaltenen ganzen Zeitfenstern prüft, ob diese Erweiterung die Dynamik besser vorhersagt.

Für mehrere Messgrößen muss ein Verlauf entlang einer Koordinate von der gemeinsamen Bewegung der anderen Eingaben unterschieden werden. Eine mit der Zeit korrelierte Temperatur kann z. B. eine gute Temperaturformel vortäuschen. Bestehende Möglichkeiten im Discovery-SDK für getrennte Messreihen, Randvalidierung und gezielte zusätzliche Messpunkte ergänzen die Diagnose. [SDK-Zugang](../java-discovery-sdk.md#wachstum-und-periodische-komponenten-untersuchen)

## Unabhängige Übertragung

Zehn festgelegte Funktionsfamilien mit je acht neuen Ziehungen wurden vor der Bewertung als öffentlicher SDK-Vergleich definiert. Jede Anpassung erhielt 144 unregelmäßige Punkte mit $1\le x\le10$. Die Auswertung verwendete jeweils 128 neue Punkte im gemessenen Bereich und 128 bei $10\le x\le14$. Ein Fall zählt, wenn der maximale absolute Fehler auf beiden Bereichen höchstens ein Prozent des jeweils größten Zielbetrags ist. Dies ist eine andere Metrik als die punktweise relative Grenze von LLM-SRBench.

| Fallgruppe | Reguläre Auswahl vorher | Mit Signalanalyse |
|---|---:|---:|
| Quadratischer Trend mit einem Sinus | 2/8 | 8/8 |
| Zwei verschiedene Frequenzen | 0/8 | 8/8 |
| Verschobenes Exponentialgesetz | 8/8 | 8/8 |
| Verschobenes Potenzgesetz | 8/8 | 8/8 |
| Gedämpfte Schwingung | 0/8 | 0/8 |
| Schwingung mit veränderlicher Frequenz | 0/8 | 0/8 |
| Alle zehn Fallgruppen | **42/80** | **56/80** |

Bei den verschobenen Wachstumsfunktionen sinkt der Median des normierten Maximalfehlers von rund $4{,}9\times10^{-4}$ bzw. $2{,}5\times10^{-4}$ auf Rundungsgenauigkeit. Auf den acht Rauschfolgen gewinnt kein neues Diagnosemodell. Bei einigen gedämpften Schwingungen und Frequenzänderungen hat eine stationäre Näherung endliche Validierungsfehler, verfehlt aber das externe Ziel. [Messwerte aller zehn Gruppen](scientific-equation-discovery/signals/controls.tsv) · [Versuchsprotokoll in Java](../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/ScientificSignalTransferTest.java)
## LLM-SRBench

Der Vergleich verwendet die frühere Vorwärtssuche mit drei parallelen Termmengen und äußeren Funktionen als Ausgangspunkt. Beide Varianten erhalten dieselben anonymisierten Zahlen. Eine Aufgabe zählt, wenn eine vor der Prüfung festgelegte Formel an jedem externen Punkt höchstens zehn Prozent relativen Fehler erreicht, bei Zielwert null also exakt null vorhersagt. Für Synth müssen die Beobachtungen innerhalb und außerhalb der Trainingsverteilung bestehen. Die nachträgliche Prüfung des gesamten Kandidatenbestands misst die mit diesen Formeln erreichbare Abdeckung. [Benchmark und vorangehender Vergleich](scientific-equation-coverage.md)

Im Hauptlauf entstehen 801 zusätzliche Kandidaten. Die reguläre Auswahl verwendet bei zwei Aufgaben je eine neue Formel. Die relative Auswahl bleibt bei 142 von 240 gelösten Aufgaben, die reguläre bei 136 und der gesamte Bestand bei 150. Jeder der drei Vergleiche ergibt auf diesem Lauf null neu gelöste und null verlorene Aufgaben. Der Erfolg auf den neu erzeugten Schwingungsdaten begründet die Verwendung für diesen Modelltyp. Auf LLM-SRBench fehlen im Hauptlauf weiterhin für 90 Aufgaben geeignete Formeln.

Über alle vier Ziehungen entstehen 3.194 zusätzliche platzierte Kandidaten (801, 787, 798 und 808 je Ziehung). Es bestehen jeweils **dieselben** Aufgaben je Auswahlverfahren vor und nach dem Zuschalten. Die 960 Vergleiche betreffen 240 verschiedene Aufgaben und vier verschiedene Trainingsziehungen bei gleichen externen Testdaten.

| Trainingsziehung | Reguläre Auswahl in beiden Varianten | Relative Auswahl in beiden Varianten | Im Kandidatenbestand erreichbar in beiden Varianten |
|---|---:|---:|---:|
| 41871 | 136/240 | 142/240 | 150/240 |
| 121 | 126/240 | 136/240 | 146/240 |
| 2025 | 128/240 | 135/240 | 149/240 |
| 777 | 132/240 | 135/240 | 144/240 |

In getrennten gepaarten Einzelziehungen mit wechselnder Anpassungsreihenfolge stieg die summierte Anpassungszeit der 960 Läufe je Variante auf dem verwendeten Rechner von 63,94 auf 68,59 Sekunden. Sieben regulär und zwei relativ gewählte Modelle stammen aus den neuen Familien. Die ICML-Veröffentlichung beschreibt 239 Aufgaben. Die hier verwendete veröffentlichte Datenrevision enthält einen weiteren Oszillator. [Datenrevision und Zählweise](scientific-equation-discovery.md#daten-und-modellwahl) · [Ergebnisse nach Aufgabengruppe](scientific-equation-discovery/signals/benchmark.tsv) · [Kandidatenzahlen und gemessene Anpassungszeiten](scientific-equation-discovery/signals/timing.tsv)

## Reproduktion

Für die mathematischen Kontrollfälle genügen Java 25 und Maven. Der zweite Aufruf erzeugt alle 160 Zeilen des Vergleichs auf 80 synthetischen Aufgaben.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=GrowthProfileSearchTest,ResidualSpectrumSearchTest,ExactSequenceSpectrumTest \
  -Dsurefire.failIfNoSpecifiedTests=false
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificSignalTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificSignalTransfer="$PWD/target/signal-kontrollen"
```

Für LLM-SRBench die [geprüften Daten vorbereiten](separable-equation-discovery.md#reproduktion-mit-java-25). Je Ziehung werden dieselben 240 Aufgaben für beide Verfahren mit anonymisierten Eingaben angepasst. Zuerst werden Rangfolgen, Formeln und Auswahl auf allen Ziehungen aus den Trainingsdaten festgelegt. Vor der externen Auswertung wird ihre unveränderte Rekonstruktion über SHA-256 geprüft. Der Ausgabepfad enthält die paarweise Auswertung in `tasks.tsv`.

```bash
daten="$PWD/target/srbench"
ziehungen="$daten/41871:$daten/121:$daten/2025:$daten/777"
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificBeamBenchmarkTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DscientificSignalData="$ziehungen" \
  -DscientificSignalOutput="$PWD/target/signale"
```

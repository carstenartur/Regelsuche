# Sobel- und Hampel-Prinzipien für eindimensionale Messausreißer

**Ergebnis vom 11. Dezember 2026:** Die lokale Nachbarschaft hilft bei
isolierten Messstörungen. In diesem Versuch rechtfertigt sie aber keinen
zusätzlichen automatischen Vorfilter vor der vorhandenen robusten Anpassung.
Die Gegenkontrolle mit echten schmalen Pulsen wird durch die Filter stark
verschlechtert. Die produktive Suche, das SDK und die Wettbewerbsprofile
behalten ihren bisherigen Stand.

## Was untersucht wurde

Der [vorab festgelegte Plan](PROTOCOL.md) wurde zusammen mit dem Java-Treiber
vor der Messung in Commit `b6d89345bb` festgehalten. Auf 216 synthetischen
Datensätzen wurden sechs Verfahren ausgeführt: unveränderte kleinste Quadrate
(LS), die vorhandene Huber-Anpassung mit MAD beziehungsweise automatischer
FFT/MAD-Wahl sowie drei Forschungsfilter vor demselben LS-Fit. Die beiden
vollständigen Wiederholungsläufe und anschließend der Reproduktionsaufruf
lieferten dieselbe Tabelle mit **1.296 Fits**.

Die Filter sehen ausschließlich die 257 Anpassungszeilen. Die 1.025 sauberen
Prüfwerte im Trainingsbereich und weitere 1.025 auf einem erweiterten Bereich
werden erst nach dem Fit ausgewertet. Für diesen Mechanismusvergleich sind die
Basisterme vorgegeben; die Formelsuche und eine Wettbewerbswertung werden damit
nicht untersucht. Ein eigenes Szenario enthält einen echten Puls, dessen Term
in der vorgegebenen Basis fehlt.

Alle Einzelwerte stehen als `results.csv` im [Prüfarchiv](evidence.zip),
die vollständigen Median- und Paarvergleiche außerdem direkt lesbar in
[summary.tsv](summary.tsv) und [comparisons.tsv](comparisons.tsv). Das Archiv
enthält zusätzlich die ausführliche JSON-Auswertung und das Maven-Protokoll;
der [Archivindex](evidence.json) bindet jede Datei mit SHA-256. Der
[Herkunftsnachweis](manifest.json) bindet Quelltexte, Java-Version,
Reproduktion und Prüfsummen. Eine fehlende oder doppelte Ergebniszeile, nicht
gepaarte Anpassungsdaten oder eine veränderte Vorhersage bei erklärter
Enthaltung werden vom Auswerter abgewiesen.

## Ergebnisse auf gleichmäßigem Raster

Die Tabelle zeigt den medianen RMSE auf den sauberen Prüfpunkten in [-1,1],
jeweils über zwölf Seeds. Kleinere Werte sind besser. Die erweiterten
Prüfbereiche und alle Ergebnisse auf unregelmäßigem Raster stehen vollständig
in der Auswertung; sie wurden nicht aus der Bilanz entfernt.

| Daten | LS | Huber/MAD | Huber/AUTO | Hampel + LS | Sobel-Betrag + LS | Sobel-Paar + LS |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Exaktes Polynom | <2e−16 | <2e−16 | <2e−16 | <2e−16 | <2e−16 | <2e−16 |
| Weißes Rauschen | 0,001527 | 0,001651 | 0,001627 | 0,001808 | 0,001512 | 0,001527 |
| Polynom mit sechs Messspitzen | 0,064024 | 0,001451 | 0,001454 | 0,001894 | 0,064143 | 0,001524 |
| Messspitzen an beiden Rändern | 0,080582 | 0,001906 | 0,001923 | 0,001922 | 0,080553 | 0,080582 |
| Welle mit sechs Messspitzen | 0,088093 | 0,002349 | 0,002339 | 0,002060 | 0,088296 | 0,002173 |
| Echter Sprung, richtiger Term vorhanden | 0,001918 | 0,002105 | 0,002115 | 0,002563 | 0,001890 | 0,001918 |
| Echter schmaler Puls, richtiger Term vorhanden | 0,001767 | 0,001813 | 0,001793 | 0,103233 | 0,033628 | 0,090362 |
| Echter Puls, passender Term fehlt | 0,155079 | 0,157300 | 0,157301 | 0,155761 | 0,155510 | 0,155531 |
| Konstanter Messversatz | 0,200271 | 0,199917 | 0,199957 | 0,200354 | 0,200233 | 0,200164 |

Die vorhandene Huber/MAD-Anpassung gibt bei den gleichmäßigen Polynom- und
Wellenfällen allen 144 eingesetzten Messspitzen ein Gewicht unter 0,25,
ohne eine weitere Zeile so stark abzuschwächen. Die Paarvariante findet
ebenfalls alle 144, verändert zusätzlich eine Zeile und lässt konstruktionsgemäß
die Randwerte unangetastet. Hampel findet die Spitzen ebenfalls, verändert
aber 108 weitere Zeilen in diesen beiden Szenarien. „Weitere Zeile“ bedeutet
hier keine eingesetzte Impulsstörung; auch diese Beobachtungen enthalten das
festgelegte Gaußrauschen.

Gegenüber Huber/MAD gewinnt das Sobel-Paar beim Polynom mit Messspitzen
achtmal und verliert viermal. Bei der Welle gewinnt es fünfmal und verliert
siebenmal. Der kleinere Median in einem Szenario ist deshalb kein Nachweis
einer allgemeinen Verbesserung. Bei echten schmalen Pulsen verlieren Hampel
und die Paarvariante je **10 von 12** Vergleichen gegen Huber/MAD; der
Sobel-Betrag verliert alle zwölf. Auch die unterschiedlichen Medianfehler
dieser Kontrolle dürfen nicht zu einem allgemeinen Rang der Methoden werden.

## Warum der direkte Sobel-Ansatz nicht genügt

Der Sobel-Operator ist eine diskrete Ableitung. Auf einer gleichmäßigen
eindimensionalen Reihe entspricht seine Ableitungsrichtung der zentralen
Differenz

\[
g_i=\frac{y_{i+1}-y_{i-1}}{2h}.
\]

Bei einer einzelnen Spitze ist **gᵢ am Mittelpunkt null**; die beiden
Nachbarpositionen tragen die entgegengesetzten Ausschläge. Die direkte
Betragsschwelle markiert daher vor allem Nachbarn der Spitze. Die hier
untersuchte Paarvariante verlangt beide Ausschläge und eine zusätzliche
lokale Medianabweichung des Mittelpunkts. Sie kann die Lage einer isolierten
Spitze finden. Ein echter, schmaler Puls kann aber genau dieselben beobachteten
Werte liefern. Ein gezielter Test macht diese Ununterscheidbarkeit in der
verwendeten Gleitkommadarstellung explizit.

[OpenCV](https://docs.opencv.org/4.13.0/d2/d2c/tutorial_sobel_derivatives.html)
beschreibt die Ableitungs- und Kantendetektionsfunktion des Operators.
[MathWorks](https://www.mathworks.com/help/signal/ref/hampel.html)
dokumentiert beim Hampel-Filter ebenfalls, dass kleine Nachbarschaften echte
Extrema als Ausreißer markieren können. Die untersuchte Paarvariante ist eine
hier definierte Forschungsheuristik, keine aus diesen Quellen übernommene
Garantie zur Trennung von Störung und Signal.

Die beiden Sobel-Varianten enthalten sich auf dem unregelmäßigen Raster und
reproduzieren dort unverändertes LS. Ihr festes Faltungsmuster wird nicht
stillschweigend auf ungleiche Abstände übertragen. Die vorhandene
Huber-Anpassung arbeitet auch dort: beim Polynom mit Messspitzen sinkt der
mediane RMSE von 0,087839 auf 0,001251, bei der Welle von 0,083489 auf 0,002005.
Hampel verändert beim echten schmalen Puls auch dort die richtige Information:
0,042057 gegenüber 0,001628 mit Huber/MAD.

## Folgerung für Regelsuche und ERBench

Die bereits vorhandene robuste Residuenanpassung ist der belegte Ansatz für
die hier untersuchten Messspitzen. Der Fehler bei einem fehlenden Pulsterm
bleibt dagegen groß: ein besserer Ausreißerfilter ersetzt keine passende
Modellfamilie. Bei ausschließlich weißem Rauschen und beim konstanten
Messversatz ergibt sich ebenfalls kein allgemeiner Gewinn durch Vorfilterung.

Eine lokale Filterung kann bei extern begründeten Sensoreigenschaften nützlich
sein, etwa wenn echte Vorgänge nachweisbar länger als eine einzelne Messung
dauern. Eine solche Zusatzinformation lag hier nicht vor. Deshalb bleiben
diese Filter im Forschungs-/Testbereich. Es wird keine neue SDK-Option und
kein weiterer automatischer Verarbeitungsschritt eingeführt.

Eine Formelpolstelle, ein ungültiges Logarithmus-/Wurzelargument oder ein
Überlauf bei der Extrapolation wird durch Glätten der Messwerte nicht behoben.
Für solche Fehler gibt es die getrennten
[Bereichsprüfungen](../guarded-formula-domains/README.md) und
[gezielten Gegenbeispiele](../adaptive-domain-witnesses/README.md).
Validierungswerte oder schlechte Formelvorhersagen nachträglich zu filtern
wäre keine Verbesserung der zuvor angepassten Formel.

## Reproduktion und Prüfung

Erforderlich sind Java 25, Maven und Python 3; Python berechnet hier keine
Modelle, sondern steuert den Lauf und fasst die Java-Ergebnisse zusammen.
Nach dem Setzen von `JAVA_HOME` aus dem Repository-Stamm:

```bash
python docs/research/one-dimensional-outliers/reproduce.py build/outlier-replay
```

Für den vorhandenen lokalen Maven-Cache sind `--maven`,
`--maven-local-repository` und `--offline` verfügbar. Der Aufruf führt zunächst
die vier neuen Mechanismuskontrollen und vier vorhandenen Robust-Fit-Tests
über Maven aus, einschließlich der vorhandenen strengen Kompilierung. Danach
folgen zwei vollständige Studienläufe und deren Bytevergleich. Das
Ausgabeverzeichnis muss neu sein.

Lokal bestanden **8 Tests ohne Fehler, Auslassungen oder Compilerwarnungen**.
Die vollständigen Tabellen waren bytegleich, SHA-256:
`c2844d1925b37e941456cce2436044e0a9e7855a3ff5766bd73931e4f8bcc135`.
Diese Qualifikation belegt den beschriebenen Mechanismusvergleich; sie ist
keine vollständige Produktprüfung und keine neue Wettbewerbseinreichung.

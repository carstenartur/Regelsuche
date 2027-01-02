# Gemeinsame Schätzung von Speicherflüssen

## Hypothese und Modell

Eine bekannte Bilanz kann den Fehler einer freien Vorhersage über viele
Zeitschritte senken. [Liu et al. (2026)](https://doi.org/10.5194/hess-30-7691-2026)
motivieren den Aufbau aus Speichern mit unbekannten Flüssen. Dieser Versuch
verwendet beobachtete Speicher und eine lineare Parameterschätzung.

`BalancedFlows.fit` nimmt eine zeitlich geordnete Tabelle, die Zahl der
Speicher und eine Liste von Kanten entgegen. Die ersten Spalten enthalten
die Bestände, weitere Spalten die äußeren Einflüsse. Alle Zeitschritte sind
gleich lang. Eine Kante trägt einen vorgegebenen Ausdruck aus
`ScientificFormula` und einen zu schätzenden Faktor. Mehrere Kanten dürfen
dieselben Endpunkte haben. Der Endpunkt `OUTSIDE` bezeichnet die Umgebung.

Mit der Inzidenzmatrix $D$ und den Basiswerten $f_j$ lautet die Schätzung

$$
\min_c \sum_t \left\| S_{t+1} - S_t - D\,\mathrm{diag}(f_j(S_t,u_t))\,c \right\|_2^2.
$$

Der vorhandene QR-Löser `CenteredLeastSquares` schätzt alle Faktoren gemeinsam.
Bei Rangmangel, negativem Faktor oder negativem vorhergesagtem Trainingsbestand
bricht die Operation ab. Eine Ersatzlösung am Rand des zulässigen Bereichs
wird dabei nicht gesucht. Die Eingabe ist auf 16 Spalten, 64 Kanten und zwei
Millionen Einträge der Designmatrix begrenzt. Ein interner Fluss wird mit
demselben Faktor abgezogen und gutgeschrieben. Ein negativer interner Basiswert
beschreibt die Gegenrichtung. Äußere Flüsse müssen an den Trainingspunkten
ihrer angegebenen Richtung folgen. `Model.step` berechnet alle neuen
Bestände auf derselben Zeile und verwirft negative oder nicht endliche
Ergebnisse. Bei eigenen Basisfunktionen bleibt die Gültigkeit außerhalb
der beobachteten Zustände zu prüfen.

## Verwendung in der Suchsprache

```text
search storage : Search := by
  budget 1000
  let law := reservoir data
  watch law
  return law
```

Die Spalten sind erster Bestand $a_t$, zweiter Bestand $b_t$ und Zufuhr
$u_t$, jeweils nichtnegativ. Das Ziel ist $b_{t+1}$. Die folgenden
Zeilen müssen dieses Ziel exakt als zweiten Bestand enthalten. Das letzte
Ziel hat keine Folgezeile und geht in die Schätzung nicht ein.
Die Befehle liefern jeweils die Einschrittformel für den zweiten Bestand.
Für die Simulation beider Speicher gibt `BalancedFlows.pair` das vollständige
Modell samt drei Flüssen zurück.

Beide Profile setzen $a'=a+c_0u-q$ und $b'=b+q-c_2 b$ an.

- `reservoir` verwendet $q=c_1 a$ für den Abfluss aus dem ersten Speicher.
- `thermal` verwendet $q=c_1(a-b)$ für einen umkehrbaren Wärmestrom. Beide
  Speicher haben gleiche Wärmekapazität. Die Bestände beziehen sich auf die
  Umgebungstemperatur.

Die Profile lehnen Faktoren ab, die für zulässige Eingaben einen negativen
Bestand ermöglichen. Bei der thermischen Variante gilt dafür $c_1+c_2\leq 1$.

## Vergleich am 2. Januar 2027

`BalancedFlowsTest.blindRolloutsKeepTheBalance` erzeugt pro Familie zwölf
synthetische Reihen. Die Testdaten des Simulators gehen in keine Anpassung
ein. Gerade Startwerte verwenden das jeweilige Modell mit Faktoren 0,7,
0,17 und 0,09. Ungerade Startwerte erhöhen den Austausch zusätzlich um den
Faktor $1+0{,}12a/(1+a)$. Die Trainingsbestände tragen unabhängige
gleichverteilte relative Fehler bis 2 Prozent. Beide Varianten erhalten
dieselben 64 Übergänge. Zwei Schritte trennen das Ende der Anpassung vom
Beginn der Wertung. Ab dem bekannten Anfangszustand läuft jede Vorhersage
48 Schritte frei, mit bekannter äußerer Zufuhr und ohne Rücksetzen der
Bestände. Der RMSE umfasst beide Speicher und alle 48 Schritte.

Die Vergleichsvariante passt pro Speicher mit `RobustEquationFit.leastSquares`
eine freie affine Formel an alle drei Eingaben an. Beide Varianten erhalten
jeweils eine CPU-Sekunde des aufrufenden Threads für Anpassung und Vorhersage.
Der Test stellt die Reihenfolge je Startwert um. Beide Verfahren enden vor
der Grenze. Die Messung schließt die Datenerzeugung aus. Die Zeiten eines
einzelnen Durchgangs mit Temurin 25.0.5 enthalten Aufwärmeffekte.

| Familie | Mittlerer RMSE frei | Mittlerer RMSE mit Bilanz | Änderung | Siege der Bilanz |
| --- | ---: | ---: | ---: | ---: |
| Wasser | 0,062574 | 0,040540 | −35,2 % | 8 von 12 |
| Wärme | 0,095969 | 0,057181 | −40,4 % | 12 von 12 |

Alle 1.152 Bilanzschritte halten die Gesamtbilanz bis auf $10^{-12}$ ein.
Bei 74803 steigt der Fehler von 0,0227 auf 0,0685. Vier Verluste betreffen
Wasserreihen mit nichtlinearem Austausch. Beide Familien übertreffen im
Mittel das Ziel von zehn Prozent Fehlerreduktion. Der Simulator kennt die
Topologie und verwendet in der Hälfte der Fälle genau die vorgegebene
Funktionsfamilie. Reale Einzugsgebiete, unbeobachtete Speicher und die
offene dynamische Formelsuche bleiben eigene Vergleichsaufgaben.

Mit `-Dbalance.report=true` prüft der Test die CPU-Grenze und protokolliert
je Zeile Startwert, Verwendung der Bilanz, RMSE und Thread-CPU-Nanosekunden.
Der gewöhnliche Test prüft Ergebnisse und Bilanz ohne Zeitvorgabe.

| Startwert | RMSE frei | ms frei | RMSE Bilanz | ms Bilanz |
| ---: | ---: | ---: | ---: | ---: |
| 74500 | 0.04885872 | 0.3685 | 0.02567157 | 0.1850 |
| 74501 | 0.05623162 | 0.3945 | 0.02631034 | 0.1612 |
| 74502 | 0.19444941 | 0.3383 | 0.10470745 | 0.1384 |
| 74503 | 0.11706785 | 0.2993 | 0.05112353 | 0.1893 |
| 74504 | 0.12320524 | 0.3960 | 0.09197608 | 0.1379 |
| 74505 | 0.17010496 | 0.3192 | 0.14807144 | 0.1859 |
| 74506 | 0.04766657 | 0.2870 | 0.03465012 | 0.1512 |
| 74507 | 0.03416947 | 0.2719 | 0.01386640 | 0.1392 |
| 74508 | 0.14345434 | 0.2904 | 0.05441681 | 0.1356 |
| 74509 | 0.07059765 | 0.2786 | 0.05167488 | 0.1683 |
| 74510 | 0.12300973 | 0.2457 | 0.06275846 | 0.1386 |
| 74511 | 0.02281107 | 0.3102 | 0.02095075 | 0.1310 |
| 74800 | 0.04975112 | 6.0847 | 0.04481308 | 10.9351 |
| 74801 | 0.02227621 | 0.6075 | 0.02261408 | 0.3893 |
| 74802 | 0.04575816 | 0.6130 | 0.03248821 | 0.4294 |
| 74803 | 0.02271395 | 0.5644 | 0.06851964 | 0.3823 |
| 74804 | 0.09639514 | 0.5614 | 0.03527794 | 0.3830 |
| 74805 | 0.02837281 | 0.5425 | 0.04740849 | 0.3205 |
| 74806 | 0.19272899 | 0.5283 | 0.04479742 | 0.3137 |
| 74807 | 0.10526835 | 0.3672 | 0.06409628 | 0.2606 |
| 74808 | 0.03970729 | 0.3555 | 0.03851696 | 0.2103 |
| 74809 | 0.06771892 | 0.4016 | 0.02479379 | 0.1918 |
| 74810 | 0.04762924 | 0.3204 | 0.02974912 | 0.2193 |
| 74811 | 0.03256462 | 0.3238 | 0.03340656 | 0.1964 |

# Gruppierte Formelsuche auf 13 Messreihen

Am 1. Januar 2027 senkte die adaptive Suche gegenüber der bisherigen Regelsuche den
gepoolten Test-RMSE auf 8 von 13 Reihen, im Median über alle 13 um 4,26 %.
Die stärkste gemessene Fremdfamilie unter derselben CPU-Grenze schlägt sie
zweimal knapp. **Keine Reihe erfüllt alle Erfolgskriterien.** Auch wenn nur
Konkurrenten zählen, die in jedem Durchgang maximal die tatsächlich verbrauchte
CPU-Zeit der adaptiven Suche benötigten, bleibt es bei zwei knappen Siegen.
Die optionale API sollte daher die bisherigen Suchprofile nicht pauschal ersetzen.

## Messwerte

RMSE in der Zieleinheit, kleiner ist besser. Alt steht für die bisherige Profilauswahl,
G für Grouped und A für Adaptive. Die beiden Prozentspalten messen die Verbesserung
von A gegenüber Alt bzw. der besten externen Referenz, positiv ist gut.
Das 95%-Intervall und die gewonnenen Teilprüfungen beziehen sich auf die Referenz.
Die letzten drei Reihen wurden für die neue Prüfung zurückgehalten.

| Messreihe | Alt | G | A | Referenz | Verfahren | ggü. Alt % | ggü. Ref. % | 95 % | Siege |
|---|---:|---:|---:|---:|---|---:|---:|---:|---:|
| CNC Ra (µm) | 0,30095 | 0,2317 | 0,23529 | 0,24518 | Forest | +21,82 | +4,03 | -9,27 bis +16,04 | 2/6 |
| Betondruck (MPa) | 7,7603 | 7,0588 | 6,7352 | 5,742 | ExtraTrees | +13,21 | -17,30 | -26,66 bis -8,77 | 0/5 |
| NOₓ 2015 (mg/m³) | 6,9263 | 10,911 | 7,6462 | 6,6492 | ET451 | -10,39 | -14,99 | -29,39 bis -3,75 | 1/3 |
| Batterie (Zyklen) | 249,74 | 193,62 | 204,38 | 162,62 | MLP | +18,16 | -25,68 | -53,81 bis -0,44 | 1/2 |
| Profilgeräusch (dB) | 4,4708 | 3,3842 | 3,3818 | 2,6758 | CatBoost | +24,36 | -26,38 | -41,60 bis -13,06 | 1/5 |
| Schleifen (µm) | 1,4605 | 1,6011 | 1,5897 | 1,4693 | ExtraTrees | -8,85 | -8,20 | -15,26 bis -0,59 | 0/5 |
| Grundwasser (m) | 0,38457 | 0,42769 | 0,41287 | 0,38464 | ExtraTrees | -7,36 | -7,34 | -12,53 bis -1,13 | 0/5 |
| I-94 (Fahrzeuge/h) | 293,76 | 260,46 | 281,25 | 244,7 | CatBoost | +4,26 | -14,94 | -26,07 bis -2,95 | 0/4 |
| CO (mg/m³) | 0,59364 | 0,60629 | 0,62243 | 0,58888 | Forest | -4,85 | -5,70 | -14,13 bis +2,07 | 1/3 |
| Rumpfwiderstand | 1,9603 | 4,0892 | 1,2488 | 1,0621 | LightGBM | +36,30 | -17,58 | -46,98 bis +0,55 | 1/5 |
| Kraftwerk (MW) | 4,3 | 4,3063 | 4,2496 | 3,6828 | ExtraTrees | +1,17 | -15,39 | -18,45 bis -12,40 | 0/5 |
| Setzmaß (cm) | 7,8744 | 8,1165 | 7,3187 | 7,0018 | Forest | +7,06 | -4,53 | -17,87 bis +5,50 | 1/5 |
| Auto MPG | 4,5136 | 4,988 | 5,0199 | 5,0447 | RBF | -11,22 | +0,49 | -7,05 bis +6,90 | 1/3 |

## Was die beiden Stufen beitragen

1. Zwei Wiederholungen mit je drei nach Gruppen getrennten Falten.
2. Abschließende Anpassung auf allen Fitzeilen, auch oberhalb der bisherigen 1.024 Stichproben.
3. Lineare und quadratische Modelle mit gleichzeitiger Logarithmierung deklarierter positiver Eingänge sowie Varianten auf Originalskala.
4. Paarbildung nach dem Kreuzprodukt der zurückgehaltenen Residuen, ohne Mittelwertabzug. Die Gewichte sind ¼, ½ und ¾.
5. Schrittweise symbolische Korrektur am negativen Gradienten des quadratischen Fehlers.
6. Lokale Sprünge, Steigungen und stetige Knickfunktionen mit Schwellen aus dem jeweiligen Training.
7. Gemeinsame regularisierte QR-Anpassung aller linearen Koeffizienten bei festen Schwellen.
8. Gleiche Ausdrucksbäume zusammenfassen, Einheitsfaktoren vereinfachen und eine kompakte Alternative mit höchstens 16 Beiträgen prüfen.
9. Deklarierte Eingangsintervalle und Gültigkeitsprüfung der Formeln einschließlich der abschließenden Anpassung.
10. Zusatzblöcke nach der beobachteten Verbesserung des internen Gruppenfehlers verteilen.

Grouped umfasst 1–3 und 9. Adaptive umfasst alle zehn Punkte, Seed 20270101 und drei Zusatzblöcke.
Die isolierte Kontrollstufe war bei CNC etwas besser. Bei Auto MPG war bereits
die alte Suche um rund 10,5 % besser als die externe Referenz. Bei NOₓ verbessert
die zweite Stufe die erste um 29,9 %, bleibt aber hinter der alten Suche.
31 von 46 adaptiven Modellen sind Mischungen, zehn gemeinsame Neuanpassungen und
fünf einzelne Grundmodelle. Der Vergleich der beiden Stufen isoliert keine
kausalen Beiträge einzelner Änderungen.

## Versuchsaufbau und Grenzen

[Ursprüngliches Protokoll](Protocol.md) und [Erweiterung](Heldout.md) beschreiben die Festlegungen.
Die zehn bekannten Reihen sind Entwicklungsdaten. Die drei zusätzlichen UCI-Datensätze
[Kraftwerk](https://archive.ics.uci.edu/dataset/294/combined+cycle+power+plant),
[Setzmaß](https://archive.ics.uci.edu/dataset/182/concrete+slump+test) und
[Auto MPG](https://archive.ics.uci.edu/dataset/9/auto+mpg) prüfen neue Ziele.
Temperaturklassen an einem Kraftwerk belegen keinen Transfer auf ein anderes Kraftwerk.
Auto MPG hat lediglich drei Testjahrgänge. Die übrigen Quellen und Prüfsummen
stehen in [fetch.py](fetch.py), [grind.py](grind.py), [sweden.py](sweden.py)
und [traffic.py](traffic.py). Schleifen nutzt Messungen während der Bearbeitung.
Schweden nutzt Wetter bis zum Vortag, I-94 sechs Stunden Vorlauf. Datenlizenzen
und Nutzungsbedingungen der Anbieter beachten. Rohdaten sind separat zu beziehen.

Je Familie und Aufteilung galt dieselbe Obergrenze von 45 Prozess-CPU-Sekunden auf
einem fest zugewiesenen logischen Kern (AMD EPYC 9V74). Mehrere Prozesse liefen
parallel auf verschiedenen Kernen. Fit, Abstimmung, Vorhersage, Java-Dateiübergabe,
JVM-Start und JIT zählen, Datenaufbereitung, Python-Import und abschließende
Testbewertung sind ausgenommen. Überschreitungen werden nach dem Lauf verworfen.
MLP auf NOₓ 2015 benötigte 45,964 s, daher entfällt die Familie für alle drei Jahre.
628 gültige Läufe. Für die 35 bekannten Aufteilungen wurden die vorherigen Referenz-
und Alt-Messungen übernommen. Alle drei Regelsuche-Varianten sind getrennte Versuche.
Über 46 Aufteilungen verbrauchten Alt 543,21 s, G 107,78 s, A 205,78 s und XGBoost
84,87 s. A schlägt XGBoost auf drei Reihen. Das Maximum von A war 26,87 s.

Pro Reihe zählt die vollständige externe Familie mit dem kleinsten gepoolten Test-RMSE.
Das ist eine nachträgliche Vergleichshürde. Die einzelnen Modelle verwenden ausschließlich
Trainings- und gegebenenfalls Validierungsziele zur Auswahl. Die Verfahren umfassen
u. a. Random Forest (Forest), Extra Trees einschließlich ET451 für NOₓ,
CatBoost, XGBoost, LightGBM, Kernelmodelle, neuronale Netze und die in
[papers.py](papers.py) nachgebauten Einstellungen. Das erlaubt keinen weltweiten
Bestwertvergleich. Abweichende Literatur-Splits und externe Challenge-Ergebnisse
ohne vergleichbare Rechenzeiten bleiben außen vor.

Erfolg verlangt mindestens 10 % weniger RMSE, höchstens gleichen MAE, mindestens
zwei Drittel gewonnene Teilprüfungen und eine positive untere Grenze im gepaarten
95%-Bootstrap. 5.000 Ziehungen ganzer Blöcke mit festen Vorhersagen und fester
Referenz, ohne Korrektur für Mehrfachvergleiche oder erneutes Training. Bei NOₓ
zählt 2015, nur die Teilprüfungen enthalten auch 2013 und 2014. Dort sind 168 Zeilen
ein Block, bei CO und Verkehr Wochen, in Schweden Monate, sonst die jeweiligen
Versuchsgruppen oder Zellen. Batteriezellen können aus derselben Charge stammen.

## Reproduktion

Mit Python 3.12, NumPy und pandas prüft `python3 verify.py` offline die Werte
aus [Fehlersummen je Block](comparison/blocks.csv), [Läufen](comparison/runs.csv),
[Methoden](comparison/methods.csv) und [Übersicht](comparison/summary.csv).
`rs_rmse` bezeichnet A, `gain` die Verbesserung gegenüber der Referenz,
`quick` die stärkste in jedem Split höchstens so lange rechnende Fremdfamilie.

Für einen neuen Durchlauf unter Linux mit Java 25 und Maven aus diesem Verzeichnis
in einer frischen Python-Umgebung ausführen. Der Zielordner muss neu sein.

```sh
python3 -m pip install -r requirements.txt
./run.sh /tmp/regelsuche-panel
```

Der Lauf lädt Messdaten und kompiliert das Mathematikmodul samt Abhängigkeiten.
Die alte Suche basiert auf `af32166`, G auf `ab7a577` und A auf `d6403cf`.
Der neue Lauf verwendet den ausgecheckten Stand für alle drei APIs, einschließlich
der späteren Zwischenspeicherung und Ausdrucksbegrenzung für G. Laufzeitabhängige
Suche, Rechner und Bibliotheken können zu Unterschieden führen. Fehlende Pflichtläufe
stoppen die Auswertung. Der im Original ausgeschlossene MLP-Gaslauf bleibt aus
Vergleichsgründen ausgeschlossen. Im Ziel liegen Vorhersagen und Auswahlprotokolle
unter `results`, Formeln und punktweise Fehler unter `comparison`.

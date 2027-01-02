# Automatische Strukturwahl auf sieben zurückgehaltenen Messreihen

**Ergebnis vom 1. Januar 2027.** Die neue Strukturwahl gewinnt auf einer von sieben Reihen gegen das Portfolio und die Zufallskontrolle zugleich. Der Median der Verbesserung gegenüber dem Portfolio ist 0 %. Der [vor der Implementierung festgelegte Maßstab](design.md) verlangte vier solche Siege, mindestens 10 % im Median und höchstens 5 % Rückschritt je Reihe. Nur die letzte Anforderung ist erfüllt. Die neue Suche bleibt experimentell. Der gemergte Stand von [PR #1859](https://github.com/carstenartur/Regelsuche/pull/1859) bleibt unverändert in Kraft.

## Vergleich der Testfehler

Gepoolter RMSE in den jeweiligen Zieleinheiten, kleiner ist besser. Zufall und Gelernt bezeichnen die Auswahl zwischen dem bisherigen Sieger und je einem neuen Vorschlag. Die letzte Spalte enthält die nachträglich stärkste der vier externen Vergleichsfamilien. Unterschiede in den letzten Nachkommastellen haben keine gesicherte praktische Bedeutung.

| Messreihe | Portfolio | Zufall | Gelernt | Externe Referenz |
|---|---:|---:|---:|---:|
| Ozon | 24,2300 | 24,2300 | 24,2300 | 12,3656 |
| Bremsweg | 17,4589 | 17,4589 | 17,4589 | 17,4338 |
| Wartezeit am Geysir | 5,8211 | 5,8211 | 5,8211 | 5,9857 |
| Quecksilberdampfdruck | 27,7743 | 9,5466 | 4,6636 | 60,1116 |
| Permeabilität | 409,0545 | 409,0545 | 409,0545 | 335,7327 |
| Absorptionsverlust | 3,2235 | 3,2235 | 3,2235 | 3,9605 |
| Baumvolumen | 2,9443 | 2,7827 | 2,9444 | 4,3012 |

## Was die Kontrollen zeigen

1. **Dampfdruck.** Die gelernte Suche gewinnt alle fünf Teilvergleiche gegen das Portfolio und drei gegen zufällige Elternwahl. Es gibt nur 19 tabellierte Werte. Nach Sichtung dieses Treffers habe ich sechs zusätzliche Verfahren auf denselben Fitzeilen und Testpunkten geprüft. Eine Antoine-Anpassung mit gerastertem Temperaturoffset erreicht 2,604 mmHg und ein kubischer Spline mit SciPy-Standardeinstellungen 1,147 mmHg. Beide schlagen 4,664 mmHg. Diese nachträgliche Prüfung steht separat in pressure.csv. Die Tabelle stammt aus dem [Handbook of Chemistry and Physics laut R-Dokumentation](https://vincentarelbundock.github.io/Rdatasets/doc/datasets/pressure.html).
2. **Auswahl.** Der neue Vorschlag allein hat auf 18 von 29 Aufteilungen weniger Testfehler als der jeweilige bisherige Sieger. Die äußere Validierung wählt ihn in sechs Fällen. Fünf davon sind die Dampfdruckfälle. Im sechsten Fall verschlechtert sich das Baumvolumen geringfügig. Die 13 verpassten Verbesserungen sind nur rückblickend erkennbar. Auf Ozon und beim Absorptionsverlust zeigen die ungefilterten Kandidaten auch starke Verluste. Ein pauschaler Wechsel wäre riskant.
3. **Aufwand.** Je Variante und Aufteilung galt ein Maximum von 45 Prozess-CPU-Sekunden auf einem Kern. Mittelwerte sind 2,70 s für das Portfolio, 3,77 s für die gelernte und 3,85 s für die zufällige Erweiterung. Die vollständige CPU-Zeit des wiederverwendeten Portfolios ist beiden Erweiterungen angerechnet. Auf allen 29 Aufteilungen ist die Zahl der Knotenvorschläge zwischen den beiden Erweiterungen gleich. 3.286 von 3.290 geprüften Vorschlägen des gelernten Arms erfüllten die numerischen und Bereichsprüfungen. Für jedes Verfahren gilt dieselbe Obergrenze, der tatsächliche Verbrauch weicht ab.
4. **Grenzen.** Ein einziger Zufallsstart je Aufteilung und kleine, teils überlappende Trainingsmengen erlauben keine Aussage über statistische Überlegenheit. Eine gute Vorhersage beweist auch keine richtige physikalische Struktur.

## Was wird gelernt?

LearnedStructureSearch.discover bildet drei Schichten aus lokalen Polynomen. Es wählt Schichttiefe, Eltern, Wechselwirkungen und Koeffizienten aus Daten. Zulässig sind lineare und quadratische Einzelfunktionen, Summen, Produkte, Interaktionen und quadratische Funktionen zweier Argumente. Die Zusammensetzung ist offen innerhalb dieser Grammatik. Auf beliebige unbekannte Funktionen erstreckt sich die Aussage nicht.

Je Schicht werden höchstens 96 Knoten geprüft. Zwei Wiederholungen einer dreifachen gruppengetrennten Prüfung liefern interne Fehler. Jede Falte verwendet ausschließlich die in ihr angepassten Eltern. Vier Knoten erreichen die nächste Schicht. VALIDATED wählt sie nach internem Fehler, RANDOM zufällig. Beide wählen am Ende den intern besten Vorschlag über alle Schichten. Die wiederverwendeten internen Fehler sind optimistisch. Die unabhängige äußere Validierung übernimmt eine Änderung nur bei strikter Verbesserung. Sie ist im Versuchsadapter implementiert. Die Java-API liefert den Kandidaten und seine Struktur. Bei Zeitabbruch ist das Ergebnis optional. Die bisherige Standardauswahl ist unverändert.

## Reproduktion

Die Basis ist Commit 9f60b26323d1452e41ff7c3d811d8c8065799d03. Das Paket enthält den Prüfplan, Rohfehler je Aufteilung, die Übersichten und Prüfsummen. Eine Nachrechnung aus den Aggregaten mit Python, pandas und NumPy ist im Versuchsordner möglich.

```sh
python3 verify.py
```

Die sieben CSV-Dateien aus [Rdatasets](https://github.com/vincentarelbundock/Rdatasets/tree/master/csv/datasets) werden für die vollständige Neumessung separat benötigt. Die Dateinamen und SHA-256-Werte stehen in sources.sha256. Für airquality zählen vollständige Zeilen aus Solarstrahlung, Wind, Temperatur und Ozon. Zeitfenster folgen bei airquality, faithful und stackloss der Tabellenreihenfolge. Die übrigen Teilungen stehen in prepare.py. Bei pressure ist die Aufgabe eine Kennlinienanpassung. Die unabhängigen Aufgaben waren kein Teil des bisherigen 16er-Vergleichs.

Nach der Kompilierung der betroffenen Module mit JDK 25 gemäß dem [Gruppenvergleich](../grouped-formulas/README.md) und dessen Python-Abhängigkeiten in einem neuen Arbeitsordner mit data/*.csv starten. Das Skript benötigt Linux und eine verfügbare CPU-Nummer. Die ursprüngliche Ausführung verteilte unabhängige Jobs auf einzelne Kerne. Die Nachrechnung läuft seriell. Zeitabhängige Profilabbrüche können einzelne Ergebnisse verändern.

```sh
bash "$REPO/research/benchmarks/learned-structures/run.sh" 0
```

Ridge, Extra Trees, Random Forest und Histogram Gradient Boosting erhielten dieselben Trennungen. Die Anpassungen mit unterschiedlichen Parametern zählen zum jeweiligen Budget. Die 203 Hauptmessungen bestehen aus 29 Aufteilungen mal sieben Varianten. Weitere 30 Messungen betreffen nur die nachträgliche Dampfdruckkontrolle.

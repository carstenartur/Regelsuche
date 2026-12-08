# Drei kompakte Zeugen für Erdős’ Minimum-Overlap-Problem

Alle drei Profile unterschreiten Hauglands publizierten 51-Zellen-Wert von 2016, dem stärksten in seiner Arbeit aufgeführten Beispiel. Die heutigen oberen Schranken auf Millionen Zellen liegen niedriger. Die Profile sind als kleine, eigenständig überprüfbare Testfälle für Regelsuche gedacht. Eine Literaturpriorität für diese Gittergrößen oder eine Optimalität innerhalb ihrer Gitter ist offen. [Haugland, Seite 2](https://arxiv.org/pdf/1609.08000) · [Katalog, Problem 1b](https://teorth.github.io/optimizationproblems/constants/1b.html)

| Zellen | Gespeicherte Höhenzähler | Gemeinsamer Nenner | Exakte obere Schranke | Dezimalwert |
| ---: | ---: | ---: | ---: | ---: |
| 68 | 34 | 1300 | 5472013 / 14365000 | 0,380926766446223 |
| 100 | 50 | 950 | 1718927 / 4512500 | 0,380925650969529 |
| 68 | 34 | 1887 | 46116883 / 121066146 | 0,380923028639237 |

Die ganzzahligen Listen stehen in `verify_compact.py`. Nach Anhängen ihrer Spiegelung ergeben sie die Zähler aller Zellen auf einem gleich breiten Gitter über einem Intervall der Länge zwei. Division durch den gemeinsamen Nenner D ergibt die Höhe f. Innerhalb des Intervalls gilt g = 1 − f, außerhalb sind beide Funktionen null.

Für jeden ganzzahligen Zellabstand k berechnet das Skript die Summe T(k) der Produkte q[i] · (D − q[i−k]) im überlappenden Bereich. Es kontrolliert die vollständige Liste aller 2N−1 Summen durch eine zweite Ganzzahlrechnung über die Koeffizienten eines Polynomprodukts. Der Überlappungswert beträgt 2T(k)/(ND²). Zwischen benachbarten Gitterverschiebungen interpoliert die Überlappung linear, weil sich die Schnittlängen der beteiligten Zellen dort linear ändern. Bei Verschiebungen außerhalb des Intervalls −2 bis 2 ist sie null. Somit erfasst das Maximum der Gitterwerte auch alle reellen Verschiebungen.

Die explorative Suche verwendete spiegelsymmetrische Profile, projizierte Hauglands 51-Zellen-Profil und ein verfeinertes Pang-Profil auf kleine Gitter, variierte Startwerte, minimierte die maximale Überlappung unter der Massengleichung numerisch und prüfte nach dem Runden massenerhaltende ganzzahlige Höhenänderungen. Die Zertifikatsprüfung benötigt ausschließlich die angegebenen Höhen und die Python-Standardbibliothek.

```sh
python3 verify_compact.py
```

Ein zweiter Suchlauf ist mit `discover_compact.py` reproduzierbar. Er verwendet ausschließlich Hauglands veröffentlichte 51-Zellen-Liste als Startprofil, berechnet Zellmittel auf 68 Zellen und variiert die 34 freien Höhen. Eine feste Zufallsstörung (Seed 3) führt zur kontinuierlichen Lösung. Beim Runden werden verbleibende Einheiten nach Rundungsfehler verteilt, bis die Masse exakt eins beträgt. Bei D = 1887 findet das Skript die unabhängig ganzzahlig kontrollierte Schranke 46116883 / 121066146 ≈ 0,380923028639237. Für die numerische Suche wurden NumPy 2.3.5 und SciPy 1.17.0 verwendet.

```sh
OPENBLAS_NUM_THREADS=1 python3 discover_compact.py
```

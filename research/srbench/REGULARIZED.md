# Was bringen regularisierte Gleichungen für Vineyard?

**9. Dezember 2026.** Auf 26 weiteren Zeilen derselben Messreihe erreicht
die neue Auswahl ein Test-R² von **0,7250**. Die bisherige stabile Auswahl
und die lineare Regression erreichen 0,5031, PySR erreicht 0,5202. Bei
kleineren Trainingsmengen bleibt die Auswahl empfindlich. Über 20
Aufteilungen der CAVA-Tabelle sinkt das Median-R² von 0,5942 auf 0,3681.
Deshalb bleibt die neue Variante optional. Der Standard des Adapters ist
weiterhin `joint/parsimonious`.

## Versuchsaufbau

[Gemessener Quellstand](https://github.com/carstenartur/Regelsuche/commit/3226624b5602c8c01626867f7ea36d01e8e123dd).
`RegelsucheRegressor(profile="robust", selection="cv_regularized")` und
`--profile robust --selection cv_regularized` ergänzen die
[stabile Auswahl](REFIT_STABILITY.md) um bis zu drei Formeln. Für höchstens
acht Merkmale entstehen folgende Kandidaten.

| Familie | Terme neben dem Achsenabschnitt |
| --- | --- |
| `ridge` | Alle linearen Terme |
| `interaction` | Lineare Terme und alle Produkte verschiedener Eingaben |
| `quadratic` | Zusätzlich alle Quadrate |

Jeder Fit standardisiert zuerst die Eingaben, dann die jeweiligen
Designspalten anhand der eigenen Trainingszeilen mit Populationsstandardabweichung.
Konstante Spalten entfallen. Eine Familie ohne zusätzliche Spalten entfällt
ebenfalls. Bei mehr als acht Merkmalen bleiben die bisherigen Regeln erhalten.
Der Achsenabschnitt bleibt frei. Zur Summe der Fehlerquadrate kommt pro
linearem Term das Quadrat des Koeffizienten hinzu. Bei Termen zweiten Grades
wird dieses Quadrat mit der Zahl der Designspalten ohne Achsenabschnitt
multipliziert. Das erweiterte lineare System wird per QR gelöst. Diese
Gewichte sind vorab festgelegt und werden für alle Tabellen beibehalten.

Zwei Durchläufe mit je drei Folds und Startwert 41871 liefern pro Regel
zwei zurückgehaltene Vorhersagen je Trainingszeile. Alle sechs Fits lernen
Skalierung, Gleichung und Koeffizienten neu. Es gewinnt der kleinste über
alle Vorhersagen gepoolte MSE nach der bisherigen Stabilitätsprüfung.
Bei Gleichstand haben die bestehenden Regeln Vorrang. Die endgültige
Gleichung wird auf allen Trainingsdaten neu geschätzt. Die Testziele
bleiben im übergeordneten Prozess. Er bewertet die übrigen Formeln erst
nach Festlegung des Gewinners. Die nachträglich beste Formel dient
ausschließlich zur Diagnose.

## Vineyard im Detail

| Test | Bisher stabil | Neu | OLS | Neue Auswahl | Bestes zulässiges neues Modell im Rückblick |
| --- | ---: | ---: | ---: | --- | --- |
| 15 → 5, Seed 42 | 0,8084 | 0,8341 | 0,8440 | Wechselwirkung | Quadratisch 0,8713 |
| 15 → 5, Seed 137 | −2,1772 | −13,7448 | −2,1772 | Quadratisch | Ridge −2,1489 |
| 15 → 5, Seed 2026 | 0,5946 | 0,5990 | 0,5381 | Quadratisch | Wechselwirkung 0,7001 |
| 20 → 26, feste Trennung | 0,5031 | 0,7250 | 0,5031 | Wechselwirkung | Quadratisch 0,7308 |

Bei Seed 42 vermeidet die neue Gleichung die Polstelle des ursprünglichen
Adapters (−1,738). Intern gewinnt die Wechselwirkung mit MSE 6,6997 gegen
7,6158 für das quadratische Modell. Eine bessere Formel ist also vorhanden,
wird aber auf diesen fünf Testzeilen verfehlt.

Bei Seed 137 beträgt der interne MSE der quadratischen Formel 7,1206
gegen 13,7481 für OLS. Die Stabilitätsprüfung verwirft keine Regel.
Bei (5, 14) und (4, 13) prognostiziert die Gleichung 14,94 und 16,19
gegen beobachtete 21 und 22. Das zweite Merkmal erreicht im Training höchstens
13. Die fünf Testziele liegen eng beisammen. Ihre Quadratsumme um das
Testmittel beträgt 5,8 bei einer Fehlerquadratsumme von 85,52. Auch die
nachträglich beste neue Formel scheitert hier. Der Fehler hat keine Polstelle.

Bei den Seeds 0 bis 19 gewinnt die Erweiterung gegenüber der stabilen
Auswahl zehnmal, liegt einmal gleichauf und verliert neunmal
(Toleranz 10⁻⁹ im R²). In 15 Fällen hätte mindestens eine zulässige neue
Formel besser abgeschnitten. Gegen OLS beträgt die Bilanz 11/0/9.
Der Median der 20 mittleren absoluten Fehler (MAE) sinkt
von 2,1652 auf 2,0886 und der schlechteste R²-Wert steigt von −21,8833
auf −14,9397. Der Median der R²-Werte verschlechtert sich dennoch.

### 26 weitere Eingabepaare

Der Fit verwendet alle 20 Zeilen der kleinen Tabelle in Originalreihenfolge.
Aus den restlichen 32 Zeilen der vollständigen Tabelle entfallen sechs
mit bereits im Training gesehenen Eingabepaaren. Diese Messreihe wurde
schon für die vorherige Studie betrachtet. Sie ist kein unabhängiger
Bestätigungssatz. Mit x = `lugs_1989` und z = `lugs_1990` lautet die auf
20 Zeilen geschätzte Formel gerundet

```text
y = 0,272069 + 4,475737 x + 1,496689 z − 0,338758 x z
```

| Verfahren | Test-R² | MAE | Sekunden einschließlich Start |
| --- | ---: | ---: | ---: |
| `robust/cv_regularized` | 0,7250 | 1,9368 | 3,06 |
| `robust/cv_stable` | 0,5031 | 2,7130 | 2,85 |
| OLS | 0,5031 | 2,7130 | 1,34 |
| PySR | 0,5202 | 2,6462 | 16,24 |

Der interne MSE ist für die Wechselwirkung mit 5,9770 niedriger als
für die quadratische Formel mit 6,1880 oder OLS mit 7,7071.

## Weitere Datensätze

Über die zwölf bereits untersuchten Tabellen und drei Seeds gewinnt
die neue Auswahl gegenüber der stabilen in 8 von 36 Fällen, 18 bleiben
gleich, 10 verschlechtern sich. In 20 Fällen gibt es mindestens einen
zulässigen neuen Kandidaten mit besserem Test-R². Auf Strogatz Shear
Flow bleiben alle drei R²-Werte bei 1,0000. Die 36 Aufteilungen schließen
die drei oben ausgewiesenen Vineyard-Seeds ein.

### Vier für diesen Versuch neu ausgewählte Tabellen

Die Auswahl und die Prüfsummen standen vor dem ersten Fit fest. Verwendet
wurden [PMLB am fixierten Commit](https://github.com/EpistasisLab/pmlb/tree/7c1f4bdc00136dc2e55c87fa6b8ba6e8af6d1a68/datasets)
und die Seeds 42, 137 und 2026. Die beiden FRI-Tabellen haben je 100 Zeilen
und fünf Merkmale. Die 30 synthetischen Ideal-Gas-Beispiele stammen aus
dem [PySR-Publikationsprojekt](https://arxiv.org/abs/2305.01582). Diese
Quelle ist daher gegenüber PySR nicht unabhängig. Die 243 Beobachtungen
von [Supernova Zg](https://doi.org/10.1145/3638529.3654087) beschreiben
ein Ereignis. Ein zufälliger Split prüft dort Interpolation innerhalb
derselben Lichtkurve. Er erlaubt keine Aussage über die Vorhersage
zukünftiger oder anderer Ereignisse.

Die folgende Tabelle zeigt das mediane Test-R² je Datensatz. Die ersten
vier Ergebnisspalten verwenden ein gemeinsames Limit von 45 Sekunden, die
letzten beiden einen separaten Vergleich mit je 90 Sekunden.

| Tabelle | Bisher stabil | Neu | OLS | Random Forest | Neu 90 s | PySR 90 s |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 624 FRI c0 | 0,6141 | 0,8880 | 0,6141 | 0,7626 | 0,8880 | 0,4601 |
| 611 FRI c3 | 0,5563 | 0,4666 | 0,1339 | 0,7354 | 0,4666 | 0,1114 |
| Ideal Gas | 0,9941 | 0,9941 | 0,9039 | 0,7227 | 0,9941 | 0,6309 |
| Supernova Zg | 0,5742 | 0,5882 | 0,5742 | 0,9981 | 0,5882 | −0,1417 (2 von 3) |

Gegenüber der stabilen Auswahl verbessert sich die Prognose auf allen
drei Aufteilungen von FRI 624 und Supernova Zg. Die zwei Verschlechterungen
entfallen auf FRI 611. Bei diesem Datensatz wäre jeweils ein besserer
Ridge-Kandidat vorhanden gewesen. Bei Seed 2026 erreicht aber auch
dieser nur 0,5113 gegenüber 0,5563 für die bisherige Auswahl. Die
Ideal-Gas-Fits behalten jeweils eine symbolische Regel bei.

| Vergleich bei 45 s | Siege / Gleichstände / Niederlagen der neuen Auswahl | Median-R² des Vergleichs |
| --- | ---: | ---: |
| Bisher stabil | 6 / 4 / 2 | 0,6219 |
| OLS | 10 / 0 / 2 | 0,6079 |
| KernelRidge | 10 / 0 / 2 | 0,5530 |
| LassoLars | 11 / 0 / 1 | 0,2538 |
| Random Forest | 7 / 0 / 5 | 0,7757 |
| AdaBoost | 7 / 0 / 5 | 0,6998 |
| SGD | 11 / 0 / 1 | −9,71 × 10²⁰ |
| MLP | 9 / 0 / 3 | 0,3756 |

Das Median-R² der neuen Auswahl beträgt über diese zwölf Aufteilungen
0,8787. Die scikit-learn-Referenzen laufen wie im
[ursprünglichen Vergleich](RESULTS.md) ohne zusätzliches Tuning auf den
Originaleinheiten. SGD divergiert teilweise. Die Bezeichnung
`sklearn_ridge` steht für KernelRidge, `ridge` für das neue lineare Modell
mit Standardisierung und freiem Achsenabschnitt. Die Zahl der Tabellen
ist gering und Aufteilungen derselben Tabelle überlappen sich.
Die Bilanzen sind deskriptiv.

Bei 90 Sekunden sind **elf von zwölf Paaren** gültig. Regelsuche gewinnt
acht und verliert drei. Das Median-R² auf diesen elf Paaren beträgt
0,8880 gegenüber 0,4601 für PySR. Bei Supernova Zg und Seed 137 enthält
die PySR-Formel einen Quotienten mit dem Zeitwert im Nenner. Eine
Testzeile hat den Zeitwert null. Der Lauf bleibt als `invalid_predict`
erhalten und zählt in keine Bilanz. Die Tabellenmediane oben verwenden
alle jeweils verfügbaren Werte. Regelsuche erzielt auf allen zwölf
Aufteilungen dieselben R²-Werte wie im 45-Sekunden-Lauf. Die Mediane
der Laufzeit betragen 8,04 s für Regelsuche und 17,73 s für die elf
gültigen PySR-Läufe. Der kleine Suchumfang erlaubt keine Aussage über
die Rangfolge bei langen Läufen oder anderen Operatoren.

## Reproduktion und Grenzen

Die [Installation](README.md#lokal-mit-maven-starten) beschreibt JDK 25,
die Python-Pakete und die fixierte Julia-Umgebung. Im Projektstamm ausführen.
Die beiden letzten Reihen benötigen für den vollständigen Vergleich PySR.

```bash
for suite in surface-vineyard surface-panel surface-blind surface-unseen surface-pysr90; do
  SRBENCH_SUITE="$suite" SRBENCH_JOBS=4 mvn -B -ntp -pl regelsuche-discovery-sdk -am \
    -Psrbench -Dtest=SrbenchComparisonTest,RepeatedEquationValidationTest,EquationFitCliTest,RegularizedResponseSurfacesTest test || exit 1
done
bash research/srbench/verify.sh
```

| Reihe | Aufteilungen | Verfahren je Aufteilung | Limit je Versuch |
| --- | ---: | ---: | ---: |
| `surface-vineyard` | 20 | 3 | 45 s |
| `surface-panel` | 36 | 3 | 45 s |
| `surface-blind` | 12 | 9 | 45 s |
| `surface-unseen` | 1 | 4 | 90 s |
| `surface-pysr90` | 12 | 2 | 90 s |

Alle Verfahren bekommen dieselben Trainings- und Testzeilen je Aufteilung,
einen CPU-Kern und dieselbe Zeitobergrenze einschließlich Prozessstart,
Fit und Vorhersage. Das schließt die Ausgabe der zusätzlichen Formeln ein.
Die ersten drei Reihen verwenden maximal vier gleichzeitig belegte
Kerne, die vierte einen und die fünfte drei. Ohne `SRBENCH_JOBS` laufen
die Versuche nacheinander. PySR 1.5.9 läuft mit Julia 1.10.10,
SymbolicRegression 1.11.3, einem Thread und einer zusätzlichen Grenze
von 12 000 Auswertungen. Die Rechenzeit wird nicht künstlich ausgeschöpft.
Der gesonderte CAVA-Originaltreiber hat eigene Zeitregeln.

Unter `target/srbench-<Reihe>` stehen `manifest.json` mit Aufteilungen
und Prüfsummen, `runs.jsonl` mit Vorhersagen und inneren Fehlern,
`scores.csv`, `paired.csv` sowie `candidates.csv` mit den nachträglich
bewerteten Formeln. Das Audit berechnet R² und MAE neu, kontrolliert
Gewinner und Ablehnungen und vergleicht die inneren Fehler aller
gemeinsamen Regeln mit denen des Kontrollarms. In der
[kompakten Tabelle](regularized-splits.csv) stehen die 69 unterschiedlichen
Aufteilungen. Die beiden Budgetstufen bleiben in getrennten Spalten.
Die Spalten `ridge`, `interaction` und `quadratic` nennen Test-R² auch für
abgelehnte Formeln. `posthoc_best_eligible` betrachtet nur zulässige
neue Formeln. Für die zwölf doppelt gemessenen Aufteilungen stammen
diese Diagnosen aus dem Lauf mit 45 Sekunden.
Leere Felder bezeichnen nicht vorgesehene Vergleiche oder fehlende Terme,
etwa eine Wechselwirkung bei nur einem Merkmal.

Alle fünf Reihen liefen lokal mit dem Python-Treiber des Maven-Profils.
Von 304 gestarteten Versuchen lieferten 303 gültige Prognosen. Der oben
genannte PySR-Lauf ist der einzige Ausfall. Eine getrennte NumPy-Rechnung
bestätigte die 225 inneren MSE und die 5 775 einzelnen Testprognosen der
neuen Kandidaten einschließlich der Wiederholungen mit anderem Zeitlimit.
Die größte absolute Abweichung einer Testprognose lag unter 1,2 × 10⁻¹².

Die Wiederholung von `surface-unseen` über Maven lieferte für alle vier
Verfahren identische Vorhersagen. Die gezielten Java-Prüfungen liefen
erfolgreich. Im breiteren SDK- und Mathematiklauf waren 256 Tests
erfolgreich und 44 übersprungen. Alle 54 lokalen Python-Tests und sieben
Upstream-Integrationstests bestanden. Der CAVA-Originaltreiber lief für
beide Fixtures mit je sechs Verfahren bei Seed 42 und bestätigte die
Werte der neuen Auswahl.

Nicht ausgeführt wurden die vollständige CAVA-Wettbewerbskonfiguration,
ein erneuter PySR-Lauf auf den zwölf älteren Panel-Tabellen mit der neuen
Auswahl, eine Suche nach optimalen Strafgewichten und die gesamte
projektweite Testsuite. Der [frühere PySR-Vergleich](REFIT_STABILITY.md)
bezieht sich auf die damalige Auswahl.

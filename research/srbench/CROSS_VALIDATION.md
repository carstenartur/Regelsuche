# Wiederholte Kreuzvalidierung mit linearer Konkurrenz

**9. Dezember 2026.** Auf 20 weiteren Vineyard-Aufteilungen steigt das
mediane Test-R² gegenüber `joint/parsimonious` von −0,3478 auf 0,5942.
Die lineare Regression gewinnt 15 der 20 internen Vergleiche. Der größte
Fehler bleibt bestehen. Auf Shear Flow bleibt das Test-R² mit dem erweiterten
Profil bei 1,0000. Auf den vier weiteren PMLB-Datensätzen gewinnt die neue
Auswahl kein einziges Paar gegen reine lineare Regression. Daher bleiben
die neuen Optionen ausdrücklich wählbar und der Standard unverändert.

## Was wird intern verglichen?

Die CLI akzeptiert `--selection cv` mit jedem Suchprofil. Das Python-Pendant
ist `RegelsucheRegressor(profile="robust", selection="cv")`. Die Kontrolle
`cv_symbolic` lässt nur die vier symbolischen Regeln antreten. Der
[Mathematikkern](../../regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RepeatedEquationValidation.java)
erhält ausschließlich die äußeren Trainingsdaten.

1. Mindestens zwölf Zeilen ergeben pro Teilung mindestens acht Lernzeilen.
   Zwei aufeinanderfolgende Fisher-Yates-Mischungen der Gruppenlabels
   `i % 3` mit einem `SplittableRandom(41871)` erzeugen je drei Gruppen.
   Die Zeilen innerhalb der Teilmengen behalten ihre Reihenfolge.
2. In jedem der sechs Durchgänge erzeugt der Algorithmus alle Kandidaten
   samt SDK-interner Validierung neu. Die Regeln `bounded`, `parsimonious`,
   `best` und `relative` teilen sich diese Rangliste. Bei `cv` konkurriert
   eine lineare Regression mit Achsenabschnitt auf denselben Lernzeilen.
   Der vorhandene zentrierte QR-Löser schätzt ihre Koeffizienten.
3. Jede Regel muss jede Zeile zweimal außerhalb ihrer jeweiligen Lernmenge
   vorhersagen. Fehlende Modelle, nicht endliche Fehler und fehlgeschlagene
   Neuanpassungen scheiden aus. Der MSE gewichtet jede der 2n Vorhersagen
   gleich. Bei Gleichstand gilt die obige Reihenfolge mit OLS an erster
   Stelle. Für den Vergleich gelten RMSE bis 32 ULP des größten absoluten
   Trainingszielwerts als gleich. Das Protokoll enthält die ungerundeten MSE.
4. Eine neue Suche auf sämtlichen äußeren Trainingszeilen liefert das Modell
   der siegreichen Regel. Damit wird ein **Auswahlverfahren** geprüft.
   Form und Koeffizienten können sich bei dieser Neuanpassung ändern.
   Testdaten beeinflussen weder die Rangliste noch die Wahl der Regel.

## Vineyard

| Seed | Standard | robust/bounded | robust/cv_symbolic | robust/cv | OLS | Gewählte Regel |
| ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 42 | −1,7384 | 0,8084 | 0,8084 | 0,8084 | 0,8440 | bounded |
| 137 | −11,1835 | −11,1835 | −11,1835 | −2,1772 | −2,1772 | linear |
| 2026 | 0,5946 | 0,5946 | 0,5946 | 0,5946 | 0,5381 | bounded |

Bei Seed 42 liegen die internen MSE der symbolischen Regeln bei 9,6052
und die der linearen Referenz bei 9,7034. Die bisherige Polstelle entfällt
durch die Wahl der robusten Wechselwirkung. Das Test-R² von OLS ist trotzdem
höher. Bei Seed 137 gewinnt OLS intern mit 13,7481 gegenüber 15,7822 für
`bounded`. Auch das bessere Modell erzielt dort ein negatives Test-R².

### Weitere 20 Aufteilungen, Seeds 0 bis 19

| Verfahren | Gewertet | Median R² | Median MAE | Schlechtestes R² |
| --- | ---: | ---: | ---: | ---: |
| joint/parsimonious | 20 | −0,3478 | 2,9538 | −24,7846 |
| robust/bounded | 20 | −0,3478 | 2,9538 | −24,7846 |
| robust/cv_symbolic | 19 | −0,2935 | 2,8437 | −24,7846 |
| joint/cv | 20 | 0,5942 | 2,1653 | −24,7846 |
| robust/cv | 20 | 0,5942 | 2,1653 | −24,7846 |
| OLS | 20 | 0,5942 | 2,1558 | −21,8833 |

Für `robust/cv` ergeben sich gegen den Standard elf Siege, fünf Gleichstände
und vier Niederlagen. Gegen OLS sind es 1/15/4. Die rein symbolische Auswahl
enthält sich bei Seed 2, weil keine symbolische Regel alle Prüfungen besteht.
Auf den übrigen 19 Paaren liegt `robust/cv` zehnmal vor ihr, fünfmal gleichauf
und viermal dahinter. Die identischen R²-Werte von `joint/cv` und `robust/cv`
bei allen 20 Aufteilungen sprechen gegen einen zusätzlichen Nutzen der
erweiterten Kandidaten auf dieser Teilstichprobe.

**Verbleibender Ausreißer bei Seed 8.** Intern gewinnt `bounded` mit MSE
5,4984 gegen 6,2885. Die neu angepasste Formel enthält den Term
`−8398,8552 · x₀ · exp(−|x₁|)`. Bei (1, 5) sagt die Formel −31,895 statt
9,5 voraus. Der MAE beträgt 12,6230 gegenüber 3,6910 bei OLS. Der Ausreißer
entsteht hier durch Extrapolation eines Exponentialterms. Eine Prüfung
auf Polstellen allein erfasst ihn nicht.

## Shear Flow und unabhängige Datensätze

Bei Shear Flow gewinnt für alle drei Seeds `bounded`. Die Formel
`cos(x₀) · cos(x₁) / sin(x₁)` erzielt jeweils R² 1,0000 und MAE unter
2 × 10⁻¹⁵. Der bisherige Standard erreicht 0,9667, 0,9570 und 0,9334.
Die ursprünglichen zwei CAVA-Fixtures wurden zusätzlich mit dem
Upstream-Auswerter für Seed 42 geprüft.

Auf zwölf PMLB-Aufteilungen erzielt `robust/cv` gegen den Standard 6/2/4
und gegen `robust/bounded` 8/1/3. Neunmal gewinnt intern OLS, dreimal
`relative`. In allen drei Fällen schlägt OLS die gewählte Formel auf
dem äußeren Test. Bei `210_cloud` mit Seed 137 sinkt das R² gegenüber
`robust/bounded` von 0,9276 auf 0,6950. Das breitere Profil und `joint/cv`
liefern auf diesen zwölf Aufteilungen jeweils dasselbe R².

### Test-R² im Vergleich bei 45 Sekunden

Die Spalten S/G/N zählen Siege, Gleichstände und Niederlagen von
`robust/cv` gegenüber dem jeweiligen Verfahren auf denselben zwölf
PMLB-Aufteilungen. Als Gleichstand gilt |ΔR²| ≤ 10⁻⁹. Das mediane
ΔR² wird aus den paarweisen Differenzen gebildet.

| Verfahren | Median R² | S/G/N | Median ΔR² |
| --- | ---: | ---: | ---: |
| robust/cv | 0,6185 | – | – |
| joint/parsimonious | 0,6208 | 6/2/4 | +0,0071 |
| robust/bounded | 0,5490 | 8/1/3 | +0,0610 |
| robust/cv_symbolic | 0,6244 | 6/3/3 | +0,0071 |
| PySR | 0,6955 | 6/0/6 | −0,0117 |
| Lineare Regression | 0,6304 | 0/9/3 | 0,0000 |
| KernelRidge | 0,3777 | 7/0/5 | +0,0764 |
| LassoLars | 0,4123 | 4/0/8 | −0,0081 |
| Random Forest | 0,6656 | 7/0/5 | +0,0363 |
| AdaBoost | 0,5711 | 9/0/3 | +0,1084 |
| SGD | −8,3834 × 10²³ | 10/0/2 | +8,3834 × 10²³ |
| MLP | −0,3535 | 9/0/3 | +0,7883 |

Die unskalierten Eingaben sind gerade für SGD ungünstig. Die extremen
negativen Werte bleiben erhalten. Gegen PySR gewinnt `robust/cv` alle
drei Aufteilungen von `678_visualizing_environmental` und verliert alle
drei von `687_sleuth_ex1605`. Der Median der Gesamtlaufzeit einschließlich
Programmstart beträgt 7,87 s für `robust/cv`, 4,49 s für `joint/cv` und
20,33 s für PySR. Die gemessenen Zeiten hängen von der Auslastung ab.

### Zweite Zeitgrenze und Vollständigkeit

Alle 84 Versuche mit 90 Sekunden ergeben exakt die Vorhersagen des
jeweiligen 45-Sekunden-Versuchs. PySR erreichte in dieser Wiederholung
bereits bei 45 Sekunden für alle 18 Aufteilungen das Ziel innerhalb der
Frist. Die höhere Grenze verändert sein festes Suchbudget von maximal
12.000 Auswertungen nicht. Frühere Zeitüberschreitungen in der
[Grundstudie](RESULTS.md) bleiben separat ausgewiesen.

| Messreihe | Gestartet | Gewertet | Enthaltungen |
| --- | ---: | ---: | ---: |
| full | 504 | 496 | 8 |
| cv45 | 108 | 108 | 0 |
| cv-vineyard | 160 | 159 | 1 |
| cv-pmlb90 | 84 | 84 | 0 |
| Gesamt | 856 | 847 | 9 |

Die acht Enthaltungen im Kontrolllauf entfallen auf die Intervallprüfung
`guarded`. Es gab keine Zeitüberschreitungen oder technischen Fehler in
diesen Messreihen. Die acht zusätzlichen CAVA-Ergebnisse stimmen bei R²
und MAE auf 10⁻¹² mit dem lokalen Treiber überein. Für die 100 Läufe
mit linearer Konkurrenz wurden die internen OLS-Fehler separat mit
scikit-learn nachgerechnet. Bei den 68 linearen Gewinnern beträgt die
größte absolute Abweichung der Testvorhersagen von scikit-learn weniger
als 8 × 10⁻¹⁴. Diese Zählung umfasst die wiederholten PMLB-Aufteilungen.

## Reproduktion und Grenzen

Die [Maven-Anleitung](README.md) beschreibt die vier Läufe und den
separaten CAVA-Test. Für die erneute Kontrollmessung wurde
[der Stand von PR #1597](https://github.com/carstenartur/Regelsuche/commit/0324e7dc2e5a58095a0b70beca773f6f130bffd9)
verwendet. Alle 54 gemeinsamen Kontrollversuche mit `cv45` ergeben exakt
dieselben Vorhersagen. Die [Einzelwerte](cv-splits.csv) enthalten pro
Aufteilung die gewählte Regel, Modellfamilie, beide internen MSE für
Gewinner und OLS, den äußeren MAE von `robust/cv` und alle aufgeführten
Test-R². `not_in_suite` markiert nicht eingeplante Vergleichsverfahren.
Bei `cv45` stammen die zusätzlichen Referenzen aus der Kontrollmessung.

Für alle Versuche gelten dieselben geordneten 75/25-Splits und ein Kern
pro Prozess einschließlich Unterprozessen. Die zeitgleich ausgeführten
Messreihen nutzten getrennte logische CPUs. Es gab keine gesonderte
Speichergrenze. JDK 25.0.5, Maven 3.9.9, Python 3.12.16, scikit-learn 1.8.0,
Julia 1.10.10, PySR 1.5.9 und SymbolicRegression.jl 1.11.3 entsprechen der
[Grundstudie](RESULTS.md). Die neuen Manifeste enthalten die Prüfsummen
der Eingaben und der maßgeblichen Quelldateien.

Die Aufteilungen derselben Tabelle überlappen sich. Die vier zusätzlichen
Tabellen sind von den CAVA-Fixtures unabhängig, aus der Grundstudie aber
bereits bekannt. Die Ergebnisse begründen keine allgemeine Rangfolge.
Das vollständige CAVA-Feld, dessen langes PySR-Profil, eine Hyperparametersuche,
weitere externe Verfahren und die vollständige Kreuzung sämtlicher Suchprofile
mit beiden neuen Regeln wurden nicht ausgeführt.

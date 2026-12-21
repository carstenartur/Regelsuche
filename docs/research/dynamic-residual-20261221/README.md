# Robuste Struktursuche und dynamische Korrektur

21. Dezember 2026 · lokaler Versuch auf Basis von [#1783](https://github.com/carstenartur/Regelsuche/commit/d1a70d9eb9433c00f57cb2be63c56db54dd1d9d8)

**Silverbox verbessert sich in allen drei Testabschnitten.** Das neue Residuenmodell senkt den RMSE gegenüber der eingereichten v2 um 0,71 bis 2,44 Prozent. Auf öffentlichen ERBench-Daten steigt die Anzahl numerisch genauer Vorhersagen gegenüber dem eingereichten Quellstand von 161 auf 356. Diesen Gewinn erzielt bereits die affine Suche. Eine neue offizielle Wettbewerbswertung liegt nicht vor.

## Versuchsaufbau

Verglichen wurden die [eingereichte ERBench-Version](https://github.com/carstenartur/Regelsuche/commit/b5b450ace959abe4892fc4694d846d8ddae694df) mit dem damaligen Profil `joint`, die [affine Variante](../affine-join-20261221/README.md) und die affine Variante mit robuster Rückwärtssuche. Die beiden jüngeren Varianten verwenden die gemeinsame Intervallauswahl. Der Vergleich zur alten Einreichung umfasst somit auch Änderungen der Modellauswahl. Der isolierte Beitrag der robusten Stufe ergibt sich aus dem Vergleich der beiden jüngeren Varianten. Jede Variante erhält dieselben Trainings- und Prüfzeilen. Erst nach der Modellwahl lädt die Auswertung die externen Zeilen.

Je JVM ein aktiver Prozessor und 420 MiB maximaler Java-Heap. In der aktuellen Suche je Fall höchstens 20 Millionen Einheiten für Erzeugung und separat 20 Millionen für Anpassung, 768 Kandidaten und 30 Sekunden Suchfrist. Beide neuen Varianten buchen aus denselben Kontingenten. Eine Huber-Anpassung belastet den Generator mit 64 Einheiten pro Zeile und Modellversuch. Die historische Version besitzt diese Zähler und Friststeuerung nicht. Alle gemessenen Laufzeiten lagen unter 13,4 Sekunden je Fall. Damit passen die Läufe in ein gemeinsames Zeitfenster von 30 Sekunden. Der tatsächliche Verbrauch ist verschieden. Die Zeitangaben der jüngeren Varianten umfassen zusätzliche Diagnosen und die Auswertung, die alte misst die Suche. Parallele Prozesse und JVM-Aufwärmung beeinflussen die Zeiten.

Als strenger numerischer Treffer zählt nur eine endliche Vorhersage, die auf **jedem** Prüfpunkt die Toleranz `1e-8 + 1e-6 * abs(y)` einhält. Als relativer Fehler dient die euklidische Norm des Fehlervektors geteilt durch die Norm des Zielvektors. Der Median bezieht sich auf die einzelnen Datensätze. Ein numerischer Treffer allein belegt keine Formelidentität.

## Fünf Erweiterungen im Mathematikkern

| Erweiterung | Umsetzung und Grenze |
|---|---|
| Rauschtolerante Rückwärtssuche | Die Suche kehrt unter anderem Kehrwert, Exponentialfunktion und Logarithmus um. Fünf Regressionen mit angepassten Huber-Gewichten schätzen Skalierung und Versatz. Jede fünfte Zeile bleibt für die interne Vorwärtsprüfung zurück. Die Stufe umfasst ein begrenztes Wörterbuch einfacher Terme. |
| Automatische Residuenanalyse | Ein eingefrorenes Basismodell liefert den Ausgangsverlauf. Die Suche passt verzögerte Terme an seine Fehler an. Sie darf ganz auf die Korrektur verzichten. |
| Dynamische Zerlegung | Ein gelernter FIR-Filter, zeitverzögerte Produkte, kubische Terme oder Sättigungsfunktionen bilden die Kandidaten. Beliebige parallele Filtertopologien werden noch nicht identifiziert. |
| Zeit- und Frequenzanalyse | Der Auswahlwert kombiniert den Zeitfehler mit diskreten Frequenzanteilen des Restfehlers. Eine isolierte Wirkung des Spektralterms wurde nicht gemessen. |
| Stabilitätsprüfung | Die Rückkopplung des Korrekturfehlers muss betragsmäßig kleiner als eins sein. Wiederholte Simulation mit gestörtem Start prüft den vollständigen Verlauf. |

Die Erweiterungen liegen in `regelsuche-math-algorithms`. Die bisherigen Standardprofile bleiben aktiv. Die Funktionen sind über `AdaptivePortfolio.robust` und `DynamicResidualSearch` aufrufbar.

## 1. ERBench

| Öffentliche Stichprobe | Historisches joint | Affin | Robust | Gewinne / Verluste gegenüber joint |
|---|---:|---:|---:|---:|
| 256 bekannte Familien × 3 | 161/768 | 356/768 | 356/768 | 196 / 1 |
| 64 weitere Familien × 2 | 21/128 | 42/128 | 42/128 | 21 / 0 |

Der frühere [Entwicklungsvergleich](../structure-reconstruction-20261220/README.md) berichtete 310 Treffer ohne und 315 mit zusätzlicher Strukturquelle. Die aktuelle Suche liegt 46 bzw. 41 Treffer darüber. Die 444 früheren Problemfälle sind eine Teilmenge des 768er-Panels.

Die 768 Trainings-Hashes und sämtliche alten Trefferentscheidungen stimmen mit dem [archivierten Lauf](../erbench/confirmation-20261212/completed/RESULTS.md) überein. 86 Familien gewinnen, eine verliert und 169 bleiben bei derselben Trefferzahl. Der einzige verlorene Fall stammt aus `syneq_3649`. Alle drei Ziehungen einer Familie gelingen nun in 95 statt 43 Familien. Auf den weiteren, bereits früher untersuchten 64 Familien verbessern sich zwölf, keine verschlechtert sich.

Auf dem großen Panel sinkt die Zahl der Fälle mit nichtendlichen Vorhersagen von 28 auf 11. Die exportierten Ausdrücke treffen numerisch in 162 bzw. 356 Fällen. Beim neuen Verfahren stimmt jede Trefferentscheidung mit der Java-Auswertung überein. Extreme Exportfehler, also nichtendliche Werte oder ein auf die maximale Trainingsabweichung vom Median skalierter RMSE über einer Million, sinken von 43 auf 28. Das 99. Perzentil bleibt unendlich. Auf dem zweiten Panel bleiben elf Extremfälle in beiden Varianten.

Der [offizielle Wert der damaligen Einreichung](../erbench/frozen-competition/README.md) beträgt 433/4.000 auf privaten Aufgaben. Dort wird auch eine konstante Differenz oder ein konstanter Faktor anerkannt. Aus den öffentlichen Ergebnissen lässt sich kein aktueller Rang berechnen.

### Symbolische Prüfung

Der begrenzte ERBench-Originalauswerter bestätigt auf dem großen Panel **51/768 für joint und 178/768 für robust**, auf dem zusätzlichen Panel **6/128 und 20/128**. Alle 1.792 Zuordnungen haben ein Ergebnis. Der Auswerter wertet eine interne Zeitüberschreitung wie eine fehlende Bestätigung. Daher sind diese Werte zeitabhängig. Nur identische Paare aus permutierter Referenzformel und Modelltext teilen sich eine Auswertung. Ein erster Versuch mit unpermutierten Referenzformeln wurde verworfen. Für die endgültige Prüfung wurde die Spaltenpermutation je Ziehung rekonstruiert und jede Trainings- und Prüfmatrix bytegenau bestätigt.

Im Archiv waren 55 Treffer für joint und 172 für das spätere Profil translated bestätigt, bei 259 bzw. 217 offenen Urteilen. Vier archivierte joint-Treffer fallen im aktuellen Lauf weg. Der aktuelle Java-Ausdruck enthält dort Gleitkommaliterale wie `-1.0` für vormals ganzzahlige Exponenten. Die native Trefferentscheidung ändert sich in keinem Fall. Ein gesicherter Vorsprung von sechs symbolischen Treffern gegenüber translated lässt sich daraus nicht ableiten.

## 2. SRBench mit Feynman und Strogatz

Lokale Stichprobe aller 133 unter diesen Präfixen gelisteten PMLB-Datensätze der abgerufenen Tabelle. Pro Datei 128 Trainingszeilen, bis zu 512 getrennte Prüfzeilen, Permutation mit Seed 20261221. Bei `feynman_I_9_18` wurde für alle Varianten die neunte Spalte mit der kleinsten absoluten Trainingskorrelation entfernt, weil der Kern höchstens acht Eingaben akzeptiert. Diese Auswahl schränkt die Aussage für diesen Fall ein. Keine vollständige offizielle SRBench-Auswertung mit mehreren Wiederholungen.

| Gruppe | Streng joint | Streng affin und robust | R² > 0,99 joint | R² > 0,99 robust |
|---|---:|---:|---:|---:|
| Feynman | 81/119 | 84/119 | 102 | 102 |
| Strogatz | 12/14 | 14/14 | 12 | 14 |
| Feynman mit Rauschen | 0/119 | 0/119 | 93 | 94 |
| Strogatz mit Rauschen | 0/14 | 0/14 | 12 | 13 |

Zusätzliche Treffer sind `I_37_4`, `II_11_27`, `III_17_37` und beide Shear-Flow-Gleichungen. Für die Rauschkontrolle erhielten ausschließlich Trainingsziele unabhängiges Gaußrauschen mit einer Standardabweichung von einem Prozent des Ziel-RMS. Gegenüber joint verschlechtert sich der mediane relative Fehler bei Feynman von 0,00442 auf 0,00491 und bei Strogatz von 0,00359 auf 0,00392. Die robuste Stufe verbessert gegenüber der affinen Suche lediglich den verrauschten Fall `I_6_2a` von 0,001476 auf 0,001395. Der zunächst durch einen parallelen Build unterbrochene Vergleich wurde für beide aktuellen Arme vollständig mit separaten Klassen wiederholt.

## 3. Silverbox

[Originalprotokoll und Modell](../silverbox/technical-report-v2.1.md). Die Auswahl unter 42 Strukturen, die Anpassung mit 48.000 Zeilen und die Validierung auf 17.062 Zeilen reproduzieren das v2-Modell. Die finalen 20 Basisparameter stimmen mit dem Archiv überein. Der Korrekturzweig lernt aus den verbleibenden Fehlern. Die ausgewählte Variante kombiniert verzögerte Änderungen der simulierten Ausgangsgröße mit tanh und einer rationalen Sättigung sowie einer linearen Rückkopplung des vorhergesagten Fehlers. Sie hat 34 zusätzliche Koeffizientenpositionen. Die Modellkomplexität wächst.

| Testabschnitt | v2 in mV | Längere lineare Korrektur in mV | Nichtlinear in mV | Senkung zu v2 |
|---|---:|---:|---:|---:|
| Multisine | 0,225626 | 0,225012 | 0,224017 | 0,71 % |
| Voller Pfeil | 0,290589 | 0,289874 | 0,283502 | 2,44 % |
| Pfeil ohne Extrapolation | 0,239058 | 0,238579 | 0,235779 | 1,37 % |

Die Pfeilabschnitte überlappen. Der Validierungsfehler sinkt von 0,221227 auf 0,220863 mV. Eine unabhängige analytische Lösung der kubischen Gleichung und anschließende Filterung in SciPy bestätigt alle sechs RMSE-Werte für v2 und die nichtlineare Korrektur mit weniger als 8·10⁻¹⁸ V Abweichung. Der Zusatzaufwand der Modellsuche kommt zum historischen v2-Fit hinzu. Der Vergleich mit der längeren linearen Korrektur kontrolliert dieses zusätzliche Suchbudget.

## 4 und 5. Wiener-Hammerstein und Parallel Wiener-Hammerstein

Grundlage sind die [Datenaufteilungen des Veranstalters](https://github.com/GerbenBeintema/nonlinear_benchmarks). Aus der Einzelmessung bilden 80.000 Werte die Anpassung, 20.000 die interne Validierung und 78.800 den Test. Parallel dienen 19 Phasen mit fünf Amplituden der Anpassung und die letzte Phase der Validierung. Die fünf separaten Val-Messungen werden erst nach dem erneuten Fit geöffnet. Wie im Referenzloader werden die beiden Perioden durch NumPy-reshape zusammengeführt. Bei allen dynamischen Aufgaben starten 50 gemessene Ausgänge die freie Simulation. Danach erhält das Modell ausschließlich Eingänge und rückgeführte Vorhersagen.

| RMSE in mV | Kurzer linearer Filter | Nichtlinear | Längerer linearer Filter |
|---|---:|---:|---:|
| Einzelstrecke | 48,257 | 47,732 | **44,050** |
| Parallel 1 | 25,118 | 24,156 | **24,095** |
| Parallel 2 | 29,287 | 26,380 | **24,258** |
| Parallel 3 | 37,769 | 34,866 | **28,475** |
| Parallel 4 | 49,020 | 47,003 | **38,532** |
| Parallel 5 | 64,699 | 60,276 | **53,217** |

Je Arm ein unverändertes Ausgangsmodell und zwölf Varianten, 24 Eingangstaps, bis zu 65.062 gleichmäßig verteilte Anpassungszeilen pro Fit und dieselben Größen der Regressionsmatrix. Bewertet werden freier RMSE und ein mit 0,1 gewichteter Spektralfehler an 16 festen Frequenzen. Ein Modell muss beide Kriterien Zeitfehler und Gesamtscore verbessern. Eine Störung der letzten Initialbedingung um ein Millionstel des Trainingsmaximums prüft die Empfindlichkeit des Verlaufs. Nichtendliche oder stark anwachsende Verläufe scheiden aus. Das ist eine empirische Stabilitätsprüfung für die beobachtete Dauer.

Ohne vorgegebenes Basismodell sind einige kurze lineare Varianten identisch. Deshalb wurde nach dem ersten Versuch eine stärkere lineare Kontrolle mit sechs zusätzlichen verzögerten Eingangstermen anstelle der sechs Zweigterme ergänzt. Die Wiederholung bestätigt alle ursprünglichen Messwerte. Die längere lineare Kontrolle gewinnt auch intern auf beiden Aufgaben. Es gibt hier keinen belegten Vorsprung vor einer früheren eigenen Einreichung.

## 6. Synthetischer FM-Test

Zwölf feste Seeds je Gruppe, 224 Trainings- und 144 spätere Prüfzeitpunkte. Die Testdaten liegen außerhalb des Trainingszeitraums. Die Kontrollgruppen und die beiden Störungsgruppen werden getrennt ausgewertet.

| Gruppe | joint | Affin und robust |
|---|---:|---:|
| Einfach frequenzmoduliert | 0/12 | 12/12 |
| Verschachtelt frequenzmoduliert | 0/12 | 12/12 |
| Zwei Träger | 0/12 | 0/12 |
| Chirp und Polynomkontrolle | 24/24 | 24/24 |
| FM mit Gaußrauschen oder Ausreißern | 0/24 | 0/24 |
| Verrauschter Kehrwert | 0/12 | 0/12 |

Der mediane relative Fehler bei verrauschter FM sinkt von 0,06536 auf 0,00672, bei Ausreißern von 0,23712 auf 0,16183. Bei zwei Trägern bleibt er bei 0,28357. Die robuste Stufe verschlechtert einen Kehrwertfall leicht. Die Wiederholungen des Kehrwerttests benutzen dieselbe Grundformel mit neuen Störungen. Die Ergebnisse begründen keinen allgemeinen Vorteil bei Messrauschen. Der Generator ist als reproduzierbarer Entwurf beigefügt. Es erfolgte keine externe Veröffentlichung.

## Prüfung und Entscheidung

Auf dem verwendeten Quellstand und nach Anwendung des Patches auf [1bce4cb](https://github.com/carstenartur/Regelsuche/commit/1bce4cb0e507957a7d6aeb7d9514e5cb2aa37282) sowie [86d04fb](https://github.com/carstenartur/Regelsuche/commit/86d04fba431715963f7edbeeb32da30a81e963e0) bestanden jeweils 95 gezielte Maven-Tests mit Java 25.0.5.1. Die optionale Studie zur Rückkopplung lief mit. Die Verweise im Strategien-Index wurden geprüft. Ein vollständiger CI-Lauf für das Gesamtprojekt steht aus.

Für Silverbox ist eine unabhängige Bestätigung der kleinen Verbesserungen mit Aufwand und Modellgröße sinnvoll. Für ERBench bleiben die Extremfehler ein Hindernis. Die neuen Verfahren bleiben optional. Es wurde keine Einreichung ausgelöst.

## Reproduktion und Herkunft

Die [Skripte](replay/reproduce.sh) benötigen Java 25, Maven, Python 3.12, GNU-Werkzeuge, curl und unzip. Vom Repository-Stamm aus in einer frischen Python-Umgebung ausführen.

```bash
python -m pip install -r docs/research/dynamic-residual-20261221/replay/requirements.txt
bash docs/research/dynamic-residual-20261221/replay/reproduce.sh
```

Der Lauf schreibt in ein neues temporäres Verzeichnis. Den Pfad gibt er beim Start aus. Er lädt die öffentliche ERBench-Referenz, PMLB und die dynamischen Messungen. `cases.tsv` enthält die gepaarten Einzelwerte. Die Dateien `silver.txt`, `wh.txt` und `par.txt` enthalten die ausgewählten Modelle und freien Testfehler. Der Generator `fm.py` lässt sich mit NumPy einzeln ausführen. Die Aufrufe sind Forschungswerkzeuge außerhalb der regulären CI. Das Skript nutzt den ausgecheckten Kern. Der Messstand oben ist älter als die nachträglichen Änderungen an #1783.

KI-Einsatz: Implementierung, Versuchsskripte, Auswertung und Bericht entstanden mit OpenAI Codex. Es wurde keine unabhängige externe Begutachtung durchgeführt.

# Geprüfte wissenschaftliche Strategien: Ergebnisse und Übernahmeentscheidungen

> **Aktueller Evidenzstand:** Beide Kalkülpanels und der FAIR-Versuch wurden
> nach der Quellwiederherstellung jeweils zweimal vollständig ausgeführt und
> verlustlos archiviert. Neue Messungen, rekonstruierte Quellen und erhaltene
> historische Aggregate sind getrennt gekennzeichnet. Die ursprünglichen
> Kalkül-/Transfer-Rohdateien und historischen individuellen Zeitdateien bleiben
> verloren; ihre alten Hashes sind keine Belege für eine wiedergewonnene Datei.
> Der aktuelle [Archivnachweis](calculus-results/README.md) und die
> [Wiederherstellungsprovenienz](RECOVERY.md) dokumentieren den Unterschied.

Stand: 10. Dezember 2026. Dieser Bericht wertet die unveränderten, vorab
festgelegten Versuche aus. Die Entscheidung ist eng begrenzt:

- **FAIR ist als ausdrückliche Option umgesetzt.** Reservierte Anbieteranteile
  beheben nachgewiesene Verdrängung, verlieren aber bei anderer Reihenfolge
  zwei bisherige Wiedergewinnungen. Sequentielle Vergabe bleibt Standard.
- **Begrenzte skalare Stammfunktionen und ausschließlich den logarithmischen
  Integralweg als optionalen Produktpfad übernommen.** Gegenüber dem bereits vorhandenen
  inversen Antwortmodell verbessert dessen Ergänzung zwei verrauschte
  Exponentialkubik-Ziehungen deutlich. Sie erhöht dort weder die Zahl sauberer
  Wiedergewinnungen noch die Zahl ausgewählter verrauschter Schwellentreffer.
- **Erste und zweite Ableitungen, logarithmische Ableitungen sowie allgemeine
  direkte und schwache skalare Integralstrategien als Forschung erhalten.**
  Ihr gemessener Nutzen rechtfertigt keinen zusätzlichen empfohlenen
  Produktionsweg. Einzelne Verbesserungen der Kandidatenabdeckung bleiben
  ausdrücklich sichtbar.
- **Standardauswahl und Lernverfahren unverändert lassen.** Die neuen
  Auswahlregeln verlieren Fälle; die Bestätigung des Lerntransfers auf neuen
  äußeren Strukturen ist negativ.

Das sind Entscheidungen aus kleinen synthetischen Panels und mathematischen
Vertragsprüfungen. Kein vollständiger Wettbewerber wurde hier geschlagen.
Quellstand, vollständige neue Replays und lokale Produktqualifikation sind
in der [Abschlusssektion](#abschließender-integrationsnachweis) belegt.
Die [unabhängige Abschlussprüfung](REVIEW.md) ist bestanden, ohne offene
Befunde. Die getrennten PRs #1638–#1641 sind veröffentlicht; ihr tatsächlicher
[Veröffentlichungsstand](PUBLICATION.md) trennt die lokale Qualifikation von
noch ausstehenden gehosteten Prüfungen und Merges. Die [Abdeckungsmatrix](COVERAGE.md) ordnet auch die übrigen diskutierten
Ansätze und die weiterhin fehlenden vollständigen Verfahren ein.

## Aktueller Nachweisstand

| Gegenstand | Tatsächlich belegter Stand |
| --- | --- |
| Kalkül A und B | Quellstand `06d2e85387b64d3931f26bfa404f732ba954d0fa`; zweimal 420 A- und zweimal 120 B-Zeilen im [vollständigen Archiv](calculus-results/README.md). A: 46 unterschiedliche Diagnosezeichenfolgen ausschließlich durch Ablehnungs-Map-Reihenfolge; B: keine solche Differenz. Werte, Formeln und sämtliche Zähler stimmen zwischen den neuen Läufen überein. |
| FAIR | Zwei vollständige 126-Läufe; alle fünf historischen zeitunabhängigen Tabellenhashes wieder erreicht. [Prüfung](portfolio/results/verification.json) und [Archiv](portfolio/README.md); Evidenzcommit `7dd0bdc`. |
| Transfer v3 | Separat rekonstruierter, vor den neuen Messungen fixierter Quellstand `85627a13e3378e721143e763b5157950e2e8f56b`; zweimal 80 Zeilen und 880/880 Nicht-Zeit-Felder gleich. Negativer Signalbefund bestätigt; der vollständige separate Beleg ist als [PR #1641](https://github.com/carstenartur/Regelsuche/pull/1641) veröffentlicht. |
| Produktion und Forschung | 58 Produktionstests und 32 Forschungstests bestanden; zusätzlich vier Kalkül- und zwei Transfer-Studienausführungen bestanden. 11 echte Maven-Produkt-JARs mit 4504 Klassen enthalten keine der vier ausgelagerten Forschungsimplementierungen. |
| Native Qualitätsprüfung | Originaler Methoden-Hotspot-Untercheck: 17 Hotspots, 0 Verletzungen, 0 aktive Ausnahmen. Kein vollständiger AI-Knowledge-Lifecycle und keine gehostete CI daraus abgeleitet. |

Die folgenden Haupttabellen beziehen sich auf die neuen vollständigen
Kalkülläufe. Historische Detailwerte und Kosten bleiben im ausdrücklich
markierten Anhang erhalten. Ein Replay auf denselben Aufgaben fügt keine
neuen unabhängigen Familien hinzu.

## Versuchsgrundlage und richtige Nenner

| Versuch | Tatsächlich verschiedene Messfälle | Methoden und Zeilen | Evidenz |
| --- | --- | --- | --- |
| Kalkül A | 8 Signalfamilien × 2 Seeds × 2 Rauschstufen = 32 Signalfälle; je 4 affine und Absolutwert-Kontrollen; 2 unabhängige Rauschkontrollen; insgesamt 42 | 10 Arme, 420 Zeilen | [Protokoll A](PROTOCOL.md), [beide aktuellen A-Läufe](calculus-results/README.md) |
| Bestätigung B | 6 neue Signalfamilien × 2 Seeds × 2 Rauschstufen = 24 Signalfälle; 4 Exponentialkontrollen und 2 Rauschkontrollen; insgesamt 30 | 4 Arme, 120 Zeilen | [Protokoll B](CONFIRMATION_PROTOCOL.md), [beide aktuellen B-Läufe](calculus-results/README.md) |
| Anbieterbudget und Auswahl | 6 saubere und 6 verrauschte nichtlineare Fälle; je 2 affine, kubische und Rauschkontrollen; insgesamt 18 | 7 Sucharme, 126 Kandidatenmengen; 5 Auswahlregeln ergeben 630 Entscheidungen | [Budgetprotokoll](portfolio/PROTOCOL.md), [vollständiger Bericht](portfolio/README.md) |
| Fragmenttransfer v3 | 6 neue äußere Signalfamilien × 2 Seeds = 12 Signalfälle; 2 affine und 2 Rauschkontrollen; insgesamt 16 | 5 Arme, 80 Zeilen | [Transferprotokoll](TRANSFER_PROTOCOL.md), [Transferbefund](#lerntransfer-neue-äußere-strukturen-widerlegen-die-breite-folgerung) |

Insbesondere sind die sauberen Signalnenner **16 in A und 12 in B**, nicht
20 beziehungsweise 14: Die zusätzlichen deterministischen Familien sind
Kontrollen. Ebenso sind die 126 Kandidatenmengen des Budgetversuchs keine
126 unabhängigen Datensätze. Dieselben 18 Ziehungen werden mit verschiedenen
Portfolios wiederholt.

A und B verwenden je 96 Beobachtungen, die unveränderte interne Aufteilung
in Anpassungs- und Auswahlzeilen sowie 201 externe Interpolations- und
201 externe Extrapolationspunkte. Vorschläge, lokale Ableitungen, Integrale
und Anpassungen erhalten nur den Anpassungsblock. Externe Zielwerte werden
erst nach der Rückgabe zur Auswertung verwendet. Die externe Bewertung
verrauschter Signale verwendet den sauberen Zielgraphen. Rauschkontrollen
besitzen dagegen neue unabhängige externe Rauschwerte. Rasterjitter,
Beobachtungsrauschen und externe Auswertung verwenden getrennte Zufallsströme.
Gebiete, Seeds, Aufwärmläufe und rotierende Armreihenfolge stehen in den
beiden Protokollen.

Die Primärentscheidung ist die gewöhnliche `best()`-Auswahl. Für einen
Fall sei `E = max(Interpolations-NMSE, Extrapolations-NMSE)`. Saubere
numerische Wiedergewinnung verlangt beide Fehler `<= 1e-8`; für verrauschte
Beobachtungen wird zusätzlich die Vorhersageschwelle `<= 1e-3` berichtet.
Das ist kein Beweis symbolischer Gleichheit. Ein materieller Gewinn halbiert
`E`, sofern der Referenzfehler über `1e-8` liegt. Ein materieller Verlust
überschreitet `2 * E_Referenz + 1e-8`.

Gemeinsame nichtfinite Ausfälle zählen weder als Gewinn noch als erfolgreiche
Wiedergewinnung. Insbesondere wäre die maschinelle Prüfung
`Infinity <= Infinity / 2` als Gewinnkriterium falsch. Diese Ausfälle bleiben
im deklarierten Nenner und werden unten separat ausgewiesen.

Der **Oraclewert** minimiert dasselbe Maximum über *einen einzelnen*
behaltenen, intern validierten Kandidaten. Er kombiniert nicht die jeweils
besten Einzelwerte verschiedener Formeln. Seine externen Zielwerte stehen
keinem ausführbaren Selektor zur Verfügung; er misst vorhandene Abdeckung,
keine einsatzfähige Vorhersageleistung.

## Panel A: Ableiten und Integrieren im Originalgraphen

Die ersten beiden Ergebnisspalten gelten für die sauberen Signalfälle, die
beiden folgenden für die verrauschten. Materielle Gewinne und Verluste
vergleichen alle 42 gepaarten Fälle mit `baseline`; vier gemeinsame
nichtfinite Kontrollausfälle je Arm bleiben gesondert erhalten.

| Arm | Ausgewählt sauber, /16 | Oracle sauber, /16 | Ausgewählt verrauscht, /16 | Oracle verrauscht, /16 | Materielle Gewinne / Verluste |
| --- | ---: | ---: | ---: | ---: | ---: |
| `baseline` | 12 | 12 | 7 | 12 | 0 / 0 |
| `direct` | 12 | 12 | 6 | 13 | 2 / 2 |
| `derivative_1` | 12 | 12 | 7 | 14 | 0 / 0 |
| `derivative_2` | 12 | 12 | 5 | 12 | 0 / 2 |
| `log_derivative` | 14 | 14 | 7 | 12 | 2 / 1 |
| `integral_1` | 12 | 12 | 7 | 13 | 0 / 0 |
| `integral_2` | 12 | 12 | 7 | 12 | 0 / 0 |
| `weak_1` | 12 | 12 | 7 | 13 | 0 / 0 |
| `weak_2` | 12 | 12 | 7 | 12 | 0 / 0 |
| `log_integral` | 14 | 14 | 7 | 12 | 2 / 0 |

Quelle: sämtliche 420 Zeilen des neuen A-Laufs und sein vollständiger
Replay im [Archiv](calculus-results/README.md), zusammengefasst in
[calculus-a-summary.json](calculus-a-summary.json), ohne nachträgliche Fallauswahl. Die einzigen zusätzlichen sauberen
Wiedergewinnungen sind beide `exp_quadratic`-Ziehungen. Sie werden sowohl
von der logarithmischen Ableitungs- als auch der Integralvariante gefunden.
Die erste Ableitung erreicht aktuell 14/16 verrauschte Oraclefälle, gegenüber
12/16 im Standardarm und historisch 13/16. Die wiederhergestellte Fassung
enthält lokale Skalierungs- und numerische Ableitungskorrekturen; ihre
Arbeitszähler und einzelne numerische Fehler sind nicht mit dem historischen
Stand identisch. Auswahlzahl und materielle Gewinn-/Verlustfälle bleiben
unverändert. Die Integral-/Schwachvarianten erster Ordnung gewinnen weiterhin
je einen verrauschten Oraclefall. Keine dieser Abdeckungsverbesserungen hebt
die ausgewählte Schwellenleistung; die erste Ableitung bleibt bei 7/16 und
hohen Zusatzkosten ein Forschungsweg. Die zweite Ableitung verliert zwei
bisherige verrauschte Schwellentreffer.

Alle materiellen Änderungen außerhalb der gemeinsamen Ausfälle sind:

| Arm und Fall | Referenz-E | Neues E | Befund |
| --- | ---: | ---: | --- |
| `direct`, `log_trend`, 7919, Rauschen 0.02 | 0.01462739312 | 0.00224647907003 | Gewinn |
| `direct`, `exp_trend`, 7919, Rauschen 0.02 | 0.000122377195898 | 0.0000593247635677 | Gewinn |
| `direct`, `log_trend`, 2657, Rauschen 0.02 | 0.00140725449553 | 0.00850069542723 | Verlust |
| `direct`, `xlog_trend`, 2657, Rauschen 0.02 | 0.000796763940006 | 0.00190514336886 | Verlust |
| `derivative_2`, `exp_trend`, 7919, Rauschen 0.02 | 0.000122377195898 | 0.00131817492737 | Verlust |
| `derivative_2`, `power_exp`, 7919, Rauschen 0.02 | 0.000394251478947 | 0.00473949920396 | Verlust |
| `log_derivative`, `exp_quadratic`, 2657, sauber | 1.62993044426e-7 | 4.25510603155e-31 | Gewinn |
| `log_derivative`, `exp_quadratic`, 7919, sauber | 9.29085960952e-8 | 2.27695855306e-30 | Gewinn |
| `log_derivative`, `log_trend`, 2657, Rauschen 0.02 | 0.00140725449553 | 0.0130226220617 | Verlust |
| `log_integral`, `exp_quadratic`, 2657, sauber | 1.62993044426e-7 | 3.55605057609e-31 | Gewinn |
| `log_integral`, `exp_quadratic`, 7919, sauber | 9.29085960952e-8 | 1.37235116621e-30 | Gewinn |

Die logarithmische Ableitung liefert gegenüber dem Integralweg keine
zusätzliche saubere Abdeckung und einen zusätzlichen Verlust. Ihre
beobachtete Gesamtdauer ist außerdem höher. A begründet daher die Wahl des
ableitungsfreien Kandidaten für die Bestätigung, aber allein noch keinen
neuen Produktnutzen: Eine inverse Antworttransformation existiert bereits.

## Panel B: Vergleich mit der vorhandenen inversen Antwortsuche

`existing_outer` verwendet das bestehende
`EquationSearchOptions.standard().withOuterFunctions()` unverändert.
`existing_plus_log` ergänzt genau diesen Pfad um denselben logarithmischen
Integralvorschlag aus A. Nach Sichtung von A wurden neue Familien, Seeds
und Gebiete im [Bestätigungsprotokoll](CONFIRMATION_PROTOCOL.md) festgelegt;
Grammatik, Rangregel, Integrationsregel, Rauschstärke und Grenzen wurden
für B nicht angepasst. Nach dem Runtime-Verlust wurde ausschließlich der
fehlende B-Datengenerator aus dem Originalprotokoll und den erhaltenen
A-Sampling-/RNG-Konventionen rekonstruiert. Die Rekonstruktion wurde vor
neuem Scoring festgelegt; eine Identität mit dem verlorenen Originalblob
wird nicht behauptet. [Provenienz](RECOVERY.md)

| Arm | Ausgewählt sauber, /12 | Oracle sauber, /12 | Ausgewählt verrauscht, /12 | Oracle verrauscht, /12 | Materielle Gewinne / Verluste gegen `baseline` |
| --- | ---: | ---: | ---: | ---: | ---: |
| `baseline` | 4 | 6 | 2 | 9 | 0 / 0 |
| `existing_outer` | 7 | 12 | 1 | 9 | 3 / 2 |
| `log_integral` | 6 | 8 | 2 | 11 | 4 / 0 |
| `existing_plus_log` | 7 | 12 | 1 | 11 | 5 / 2 |

Die entscheidende Paarung ist `existing_plus_log` gegen `existing_outer`.
Sie hat **zwei materielle Gewinne und keinen materiellen Verlust** über
alle 30 Fälle. Beide Gewinne betreffen dieselbe neue äußere Familie:

| Verrauschter `exponential_cubic`-Fall | E mit vorhandenem inversen Pfad | E mit zusätzlichem Log-Integral | Fehlerfaktor | Interpolations-NMSE der neuen Auswahl |
| --- | ---: | ---: | ---: | ---: |
| Seed 4457 | 0.115815233658 | 0.00280338438456 | 41.3126 | 0.0000549224179833 |
| Seed 10007 | 11.0286188046 | 0.0321474456084 | 343.0636 | 0.000141459477488 |

Quelle: [alle 120 Bestätigungszeilen](calculus-results/README.md).
Bei beiden verbesserten Fällen bestimmt die Extrapolation den Gesamtfehler.
Beide bleiben oberhalb der verrauschten Sekundärschwelle `1e-3`. Die
zusätzlichen sauberen Kubiktreffer gegenüber `baseline` waren bereits durch
`existing_outer` abgedeckt. Die Zahl sauberer Wiedergewinnungen bleibt deshalb
bei **7/12**, die Zahl ausgewählter verrauschter Schwellentreffer bei **1/12**.
Dies ist ein wiederholter, enger Vorhersagegewinn, keine allgemeine neue
Wiedergewinnungsquote.

Der reine Log-Integralarm ersetzt den vorhandenen inversen Pfad nicht
gleichwertig: Gegen `existing_outer` gewinnt er vier materielle Paarungen,
verliert aber die saubere `exponential_root_linear`-Ziehung mit Seed 10007
(`1.87051860738e-7` statt `4.03527265496e-9`). Zwei seiner verrauschten
Gewinne entstehen dadurch, dass er die bestehenden Außenfunktionsverluste
gar nicht übernimmt. Die Kombination behält diese beiden Verluste gegenüber
`baseline`: `exponential_sine_linear`, Seed 4457, steigt von
`0.00288247933143` auf `0.00746367435017`; `exponential_quadratic_sine`,
Seed 4457, von `0.0010842770755` auf `0.00636041932982`. Sie sind keine
zusätzlichen Verluste durch das Log-Integral, aber auch kein verschwundener
Nachteil des bestehenden optionalen Pfads.

### Abdeckung bleibt von Auswahl verschieden

In B besitzen `existing_outer` und `existing_plus_log` beide **12/12**
saubere Oracletreffer, während die tatsächliche Auswahl nur **7/12** erreicht.
Die fünf sauberen Auswahlverluste betreffen beide
`exponential_sine_linear`-Ziehungen, beide
`exponential_quadratic_sine`-Ziehungen und `exponential_root_linear` mit
Seed 4457. Bei der letzten Familie ist die andere Ziehung bereits erfolgreich.

Bei verrauschten Signalen steigt die Oracleabdeckung durch das Log-Integral
von **9/12 auf 11/12**: zusätzliche Schwellentreffer entstehen für
`exponential_cubic` und `exponential_quadratic_sine`, jeweils Seed 4457.
Die Auswahl nutzt sie nicht. Für die Kombination liegen damit zehn
verrauschte Fälle oberhalb `1e-3`, obwohl ein einzelner behaltener Kandidat
die Schwelle erreicht. Zum Beispiel erreicht der Oraclekandidat bei der
verbesserten Kubikziehung 4457 `E = 1.77838746477e-6`, die Auswahl aber
`0.00280338438456`.

Die TSVs enthalten auch die vorhandenen parsimonischen, relativen und
extrapolationsbezogenen Alternativen. In B erhöht die relative Auswahl bei
`existing_plus_log` die verrauschten Schwellentreffer auf 5/12, in A verliert
dieselbe vorhandene Regel jedoch bei `baseline` zwei Treffer gegenüber
`best()` (5/16 statt 7/16). Diese Diagnose ist kein unabhängiger Anlass für
eine nachträglich ausgewählte neue Standardregel.

## Kontrollen und nichtfinite Vorhersagen

In A treffen alle Arme beide sauberen affinen Kontrollen und beide
verrauschten affinen Kontrollen an der jeweils geltenden Schwelle. Auf den
zwei unabhängigen Rauschkontrollen gibt es bei Auswahl und Oracle **keine
falsche Wiedergewinnung**. Ein ausgegebenes, extern erfolgloses Modell ist
damit noch keine automatische Enthaltung.

Alle vier Absolutwert-Kontrollen scheitern in **jedem** A-Arm. Die ausgewählte
Familie `sparse_rational` liefert folgende Endlichkeitszahlen:

| Seed | Rauschstufe | Endliche externe Vorhersagen, /402 | Interpolations-NMSE |
| --- | ---: | ---: | ---: |
| 2657 | 0 | 400 | unendlich |
| 2657 | 0.02 | 399 | unendlich |
| 7919 | 0 | 401 | unendlich |
| 7919 | 0.02 | 399 | unendlich |

Diese gemeinsame Schwäche wird weder ausgefiltert noch als Erfolg einer
Erweiterung gezählt. Insgesamt sind in A 168750 von 168840 ausgewählten
externen Punktvorhersagen endlich. Alle Signalfälle sind an allen externen
Punkten endlich; die 90 nichtfiniten Punktvorhersagen entstehen durch die
zehnmalige Wiederholung der neun Kontrollausfälle. Endliche interne
Stichproben garantieren keinen sicheren kontinuierlichen Definitionsbereich.

In B sind **48240/48240** ausgewählte externe Punktvorhersagen endlich.
Alle Arme treffen 2/2 saubere Exponentialkontrollen; bei verrauschten
Exponentialkontrollen erreicht die Auswahl 1/2 und der Oracle 2/2.
Die beiden Rauschkontrollen werden in keinem Arm wiedergewonnen. Bei
Seed 4457 bleibt ihr ausgewählter Fehler mit `E = 435.010148077` sogar sehr
groß; die Endlichkeit allein belegt keine brauchbare Prognose.

## Verbrauchte Arbeit und beobachtete Zeit

Die folgenden AST-Zähler messen ausschließlich die zusätzliche Anbieterarbeit.
Der unveränderte Standardkatalog und der zusätzliche vorhandene
Außenfunktionskatalog sind nicht in diesen Zählern enthalten, wohl aber in
der gemessenen gesamten Discovery-Aufrufzeit. `0` bei `existing_outer`
bedeutet deshalb **keine gemessene Anbieter-AST-Arbeit**, nicht kostenloses
Rechnen. Datenerzeugung und nachfolgende externe Bewertung liegen außerhalb
dieser Aufrufzeit.

### Panel A, aktueller erster Lauf, jeweils alle 42 Aufrufe

| Arm | Innere AST-Auswertungen | Äußere gemeinsame AST-Auswertungen | Summe | Zeit, ms |
| --- | ---: | ---: | ---: | ---: |
| `baseline` | 0 | 0 | 0 | 228.000 |
| `direct` | 0 | 163567729 | 163567729 | 1471.985 |
| `derivative_1` | 74136506 | 9822938 | 83959444 | 871.656 |
| `derivative_2` | 77711594 | 29674631 | 107386225 | 959.958 |
| `log_derivative` | 51678471 | 22779179 | 74457650 | 747.603 |
| `integral_1` | 3539232 | 30503372 | 34042604 | 446.312 |
| `integral_2` | 4825296 | 44173708 | 48999004 | 556.380 |
| `weak_1` | 3771864 | 30280786 | 34052650 | 551.401 |
| `weak_2` | 5057928 | 43001417 | 48059345 | 610.220 |
| `log_integral` | 2568816 | 31861236 | 34430052 | 439.272 |

### Panel B, aktueller erster Lauf, jeweils alle 30 Aufrufe

| Arm | Innere AST-Auswertungen | Äußere gemeinsame AST-Auswertungen | Summe | Zeit, ms |
| --- | ---: | ---: | ---: | ---: |
| `baseline` | 0 | 0 | 0 | 185.451 |
| `existing_outer` | 0 | 0 | 0 | 245.777 |
| `log_integral` | 2761488 | 44899166 | 47660654 | 575.681 |
| `existing_plus_log` | 2761488 | 44899166 | 47660654 | 565.969 |

Die Zusatzqualität der Kombination in B kostet also zusätzliche Such- und
Anpassungsarbeit. Die beobachtete Gesamtdauer steigt gegenüber
`existing_outer` von 245.777 auf 565.969 ms. Das ist kein Vergleich gleicher
FLOP-Zahlen und kein Geschwindigkeitsvorteil. Kurze JVM-Zeiten auf einem
geteilten Rechner rechtfertigen ohnehin keine allgemeine Latenzaussage.

Die endlichen Grenzen wurden in allen gespeicherten Zeilen eingehalten:
direkte Suche höchstens 4000000 zusätzliche AST-Auswertungen; Kalkülarme
höchstens 2000000 innere und 2000000 äußere je Aufruf. Der direkte Arm in A
verbraucht 8032 Kandidatenversuche und 7681 Anpassungsstarts über alle Fälle;
bei den Integral-/Schwacharmen gelangen je Aufruf höchstens acht Vorschläge
zum äußeren Fitter. Gleiche Obergrenzen erzeugen ersichtlich sehr
unterschiedlichen Verbrauch.

### Zusätzliche Arbeit außerhalb der AST-Zähler

| Panel und Arm | Primitive-Knotenbesuche | Vorverarbeitungseinheiten | Erfasste lineare Systeme | Reservierte innere QR-Arbeit | Nicht unterstützte Primitive |
| --- | ---: | ---: | ---: | ---: | ---: |
| A `derivative_1` | 24946 | 166278 | 3024 | nicht separat erfasst | 634 |
| A `derivative_2` | 25859 | 166278 | 3024 | nicht separat erfasst | 666 |
| A `log_derivative` | 17004 | 110852 | 2016 | nicht separat erfasst | 408 |
| A `integral_1` | 14698 | 2480004 | 2117 | 13104576 | 112 |
| A `integral_2` | 17302 | 3103338 | 2117 | 21943872 | 112 |
| A `weak_1` | 14698 | 9737930 | 4180 | 5799552 | 112 |
| A `weak_2` | 17302 | 10356554 | 4180 | 10552704 | 112 |
| A `log_integral` | 9904 | 1615178 | 1356 | 8322048 | 84 |
| B `log_integral` | 9996 | 1736139 | 1472 | 8817408 | 80 |
| B `existing_plus_log` | 9996 | 1736139 | 1472 | 8817408 | 80 |

Quelle sind die getrennten Diagnosespalten in [A](calculus-results/README.md)
und [B](calculus-results/README.md). Die Ableitungszeilen zählen
lokale Polynomschätzungen, nicht alle verschachtelten und äußeren QR-Lösungen.
Ihr TSV-Wert null für `linear_algebra_work` bedeutet, dass dafür kein
gesonderter QR-Arbeitszähler ausgegeben wird. Die Formel-Fit-Grenzen
beschränken diese Rechnungen weiterhin; null wäre kein zulässiger Beleg
für fehlende Rechenkosten. Rekonstruktionsauswertungen sind bereits im
inneren AST-Zähler enthalten und dürfen nicht nochmals addiert werden.

Die Integral-QR-Arbeit reserviert pro Lösung
`rows * (8 * columns^2 + 8 * columns + 8)` Einheiten. Das ist eine sichtbare
obere Arbeitsrechnung, kein gemessener FLOP-Zähler. Vorverarbeitung zählt
andere Operationen als AST-Auswertung. Diese verschiedenartigen Einheiten
werden nicht zu einer scheinbar normierten Gesamtkostenmetrik addiert.

Die eingefrorenen Ableitungsparameter sind Fenstergröße 9, Polynomgrad 4,
höchstens 1024 Zeilen und 100000 Designzellen sowie 24
Rekonstruktionsversuche. Die Integralgrenzen sind 512 Zeilen, 64 Strukturen,
8 Vorschläge, 24 Fenster mit höchstens 21 Punkten, 300000
Vorverarbeitungseinheiten, 20000 Primitive-Arbeitseinheiten sowie je
2000000 innere AST- und QR-Arbeitseinheiten. Der äußere Fitter behält
128 Versuche, 95 Knoten, Tiefe 16, 20 Parameter, 16 Iterationen und Seed
6817; die direkte Vergleichssuche erhält 256 Versuche und den doppelten
AST-Deckel. Vollständige Einstellungen und Diagnosen gehören zum
eingefrorenen Runner und den Rohdaten.

Alle zulässigen Integralaufrufe erreichen die innere Strukturgrenze; das
ist kein Vollständigkeitsnachweis. In A lehnen beide logarithmischen
Verfahren 14 Fälle wegen ihres Vorzeichen-/Logarithmusvertrags ab. In B
betrifft diese Ablehnung die zwei Rauschkontrollen. Die übrigen Kandidaten
des Standardportfolios bleiben verfügbar. Äußere Auswertungsgrenzen werden
in A bei `derivative_2` einmal, `integral_1` einmal, `integral_2` dreimal,
`weak_1` einmal, `weak_2` zweimal und `log_integral` viermal erreicht; in B
bei jedem Log-Integralarm dreizehnmal. Der direkte A-Arm endet 40-mal an der
Auswertungs- und zweimal an der Kandidatengrenze. Diese Zeilen bleiben in
sämtlichen Summen.

## Faire Anbieterbudgets und die unveränderte Auswahl

Der [separate eingefrorene Budgetversuch](portfolio/README.md) vergleicht
gleich große globale Obergrenzen und feste, familienunabhängige
Anbietergrammatiken. Alle zusätzlichen Sucharme verbrauchen tatsächlich
9996 von 10000 AST-Auswertungen pro Fall. Zwei Anbieter erhalten in FAIR
je 16 Versuche und 5000 Auswertungen; ungenutzte Reserven werden nicht
zurückgeholt und Anbieter nicht neu gestartet.

| Anbieterreihenfolge | Saubere Wiedergewinnung sequentiell, /6 | Saubere Wiedergewinnung FAIR, /6 | Folgerung |
| --- | ---: | ---: | --- |
| Nur `nested` | 6 | 6 | Einzelanbieter erhält den ganzen Etat |
| `powers`, dann `nested` | 0 | 4 | Reservierung verhindert vollständige Verdrängung |
| `nested`, dann `powers` | 6 | 4 | Halbierung verliert die zwei spät erreichbaren Strukturen |

Der Standardarm ohne Anbieter trifft 0/6 dieser sauberen nichtlinearen
Fälle. Alle Arme treffen die vier affinen/kubischen Kontrollen; alle
verrauschten nichtlinearen Wiedergewinnungszahlen an der strengen
`1e-8`-Schwelle sind 0/6, alle falschen Rauschwiedergewinnungen 0/2.
Jeder der sechs zusätzlichen 18-Aufruf-Arme verbraucht 179928
AST-Auswertungen und 252 Versuche. Über die 54 FAIR-Aufrufe bleiben 972
Versuchsplätze und 216 Auswertungen ungenutzt. Die gesamten Discovery-Zeiten
aller 126 Aufrufe betragen im neuen ersten Lauf 1078.183 ms und im neuen Replay 1042.836 ms. Die [Stufentabellen](portfolio/results/first/stages.tsv) erhalten
zusätzlich Callbackzeit und lokale Reservierungsrechnung.

Für die Auswahl wurden 14080 unveränderte Kandidaten über 126 Mengen
gespeichert, 61 bis 136 je Menge. Die Auswahlregeln lesen ausschließlich
interne Kandidatenfelder und schreiben ihre Entscheidungen vor dem Lesen
der getrennten externen Fehler. Hier gelten die im Budgetprotokoll
festgelegten kontinuierlichen Gleichstandstoleranzen, nicht das
Faktor-zwei-Kriterium der Kalkülpanels.

| Auswahlregel | Gewinne gegen Produktion | Gleichstände | Verluste | Strenge Treffer, /126 |
| --- | ---: | ---: | ---: | ---: |
| Produktion | 0 | 126 | 0 | 54 |
| Vorhandene parsimonische Auswahl | 7 | 119 | 0 | 54 |
| Unbestraftes schlechtestes internes NMSE | 14 | 88 | 24 | 54 |
| Mittleres internes NMSE mit vorhandener Komplexitätsstrafe | 11 | 104 | 11 | 54 |
| Einfachste Formel innerhalb 10 Prozent | 9 | 109 | 8 | 54 |

Die sieben parsimonischen Gewinne wiederholen nur zwei verrauschte
Datensätze. Sie sind kein siebenfach unabhängiger Nachweis. Alle fünf
Regeln haben dieselben 54 strengen Treffer wie der externe Oracle,
null strenge Auswahlverluste und null falsche Treffer auf den vierzehn
wiederholten Rausch-Kandidatenmengen. Das verdeckt dennoch große
kontinuierliche Auswahlverluste: Bei `powers_then_nested`, FAIR,
`nested_early_noisy`, Seed 13007, beträgt das ausgewählte
Interpolations-NMSE `0.000160487`, aber das Extrapolations-NMSE
`37.583045`; ein einzelner behaltener Kandidat erreicht für das Maximum
`0.000283240`. Externe Oraclelabels lösen dieses Auswahlproblem nicht
als zulässiger Algorithmus.

Alle 630 ausgewählten Resultate sind auf allen 512 externen Punkten endlich.
Über alle Kandidaten sind 7186231 von 7208960 Punktvorhersagen endlich;
nichtfinite Kandidaten erhalten unendlichen externen Fehler. Die
Auswahlskriptausführung einschließlich Lesen, Gruppieren und Schreiben
dauert in den neuen Läufen 121.410 beziehungsweise 106.709 ms, ohne neuen Fit. Der dokumentierte
Scan hat eine Obergrenze von 112640 Kandidatenbesuchen. Die
[verlustfreie Evidenz](portfolio/README.md) erhält alle Kandidaten,
externen Fehler, Entscheidungen und Qualifikationslogs.

## Lerntransfer: neue äußere Strukturen widerlegen die breite Folgerung

Die frühere [Fragmentstudie v2](https://github.com/carstenartur/Regelsuche/blob/feature/scientific-learning-certificates-20261210/docs/research/competitive-discovery/fragments.md)
erzielte 6/12 Signaltreffer mit relevanten Fragmenten gegenüber 0/12 ohne
oder mit irrelevanter Erinnerung. Sie benutzte nach einer Reparatur der
Aufzählungsreihenfolge neue Beobachtungen derselben Entwicklungsfamilien.
Sie war keine unberührte Prüfung neuer äußerer Elternstrukturen.

Das wiederhergestellte [Transferprotokoll v3](TRANSFER_PROTOCOL.md) erklärt
neue rationale und exponentielle Elternstrukturen. Die ursprünglichen
v3-Quelledits und Rohzeilen gingen verloren. Eine getrennte Rekonstruktion
wurde vor beiden neuen Ausführungen in
`85627a13e3378e721143e763b5157950e2e8f56b` festgelegt. Sie ändert keine
Produktionssuche, kein Lernen, keinen Fitter und keinen Selektor.
Der vollständige [Transferbericht und seine Rohdateien](https://github.com/carstenartur/Regelsuche/blob/feature/fragment-transfer-v3-recovery-20261210/docs/research/competitive-discovery/FRAGMENT_TRANSFER_V3_RECOVERED.md)
sind im separaten [PR #1641](https://github.com/carstenartur/Regelsuche/pull/1641)
veröffentlicht. Sein Branch ist `feature/fragment-transfer-v3-recovery-20261210`. Ein Vergleich mit den verlorenen ursprünglichen Rohzeilen
oder ein Beweis identischer Originalquellen wird nicht behauptet.

Ohne Anbieter, mit irrelevanten Fragmenten, mit relevanten gefrorenen
Fragmenten, mit kalibrierten Prioritäten und mit direkter rekursiver Suche
gilt in beiden neuen Läufen durchweg: **0/12** ausgewählte Signaltreffer,
**0/12** Oracletreffer, **2/2** affine Kontrollen und **0/2** falsche
Rauschtreffer. Der ausgewählte mediane Signalfehler ist überall
`0.0002202422598855`, der mediane Oraclefehler `0.0001846998434295`.
Alle zwölf ausgewählten Signalfehler und -ausdrücke sowie ihre Oraclefehler
entsprechen dem Standardarm. Es gibt keine materielle Verbesserung oder
Verschlechterung. Kleine numerische Änderungen nur in den bereits gelösten
affinen Kontrollen ändern keine Erfolgsklassifikation.

| Transferarm, je 16 Fälle | Zusätzliche AST-Auswertungen | Neuer Lauf 1, ms | Neuer Lauf 2, ms |
| --- | ---: | ---: | ---: |
| Ohne Anbieter | 0 | 220.446 | 196.283 |
| Irrelevante Fragmente | 31999916 | 621.482 | 630.488 |
| Relevante gefrorene Fragmente | 31999911 | 605.001 | 593.511 |
| Relevante kalibrierte Prioritäten | 31999911 | 614.991 | 619.939 |
| Direkte rekursive Vorschläge | 31999897 | 475.864 | 446.579 |

Die Kalibrierung benötigt pro Wiederholung zusätzlich 11999977
AST-Auswertungen und 961.038 beziehungsweise 957.113 ms. Die Ergebnisse
bestätigen den historischen negativen Aggregatbefund, sind aber neue
Messungen. Die beiden neuen 80-Zeilen-Dateien stimmen in **880/880
Nicht-Zeit-Feldern** und in den Kalibrierungsstatistiken überein; nur
`milliseconds` ist ausgeschlossen. Beide Studienausführungen bestanden
unter Java 25 und Maven 3.9.16 mit je einem JUnit-Studientest ohne Fehler,
Fehlschlag oder übersprungenen Fall. Das ist deterministischer Replay der
Rekonstruktion, keine zweite unabhängige Familienbestätigung.

Mehr Priorität für bekannte Fragmente hat unter diesen Grenzen die fehlende
neue Kombination nicht erzeugt. Ein breiter Transfer- oder Lernvorsprung
bleibt unbelegt. Die historischen Zeitaggregate werden im Anhang bewahrt.

## Reproduzierbarkeit und mathematischer Produktumfang

Die vollständigen neuen Kalkülläufe stammen vom vor ihrer Ausführung
festgelegten Quellstand `06d2e85387b64d3931f26bfa404f732ba954d0fa`.
Das [Manifest](calculus-results/raw-manifest.json) bindet vier Roh-TSVs,
sechs Qualifikations-/Studienlogs und die Quellprovenienz an ihre Hashes.
Die [Archivbeschreibung](calculus-results/README.md) enthält Wiederherstellungs-
und Auswertungsbefehle; alle Rohzeilen einschließlich Ausfällen sind erhalten.

| Neue vollständige Datei | Datenzeilen | SHA-256 |
| --- | ---: | --- |
| `calculus-a-recovered.tsv` | 420 | `1f708afff2abb79eb1728435ee6cf35531ee7f4983d5d106b7edf410c558fe54` |
| `calculus-a-replay.tsv` | 420 | `b05d912e790d0bf75887e4c5438ae343d4b5006a53d27ef1bccd6d2473cadd01` |
| `calculus-b-recovered.tsv` | 120 | `4a5d70015a5f9de6b836dd9e5074ed773c9be958492534e7cc97587d149848e6` |
| `calculus-b-replay.tsv` | 120 | `2820f37f7887ecfd728fdf0d7c0618e248e099193f3e05919239b4e10c3e691f` |

[analyse.py](analyse.py) vergleicht jeden ausgegebenen Nicht-Zeit-Wert.
In A unterscheiden sich 46 `inner_diagnostics`-Zeichenfolgen nur in der
Reihenfolge der Einträge innerhalb von `rejections={...}`. Die Auswertung
sortiert ausschließlich diese Schlüssel-Wert-Paare, verwirft keinen Zähler
und prüft Format sowie eindeutige Schlüssel. Alle Formeln, Fehlerwerte,
Statuswerte und Arbeitszähler stimmen zwischen den neuen Läufen überein.
B benötigt keine Map-Normalisierung. Die rohen Zeichenfolgen und beide
Zeitmessungen bleiben im Archiv; eine rohe Bytegleichheit außerhalb der
Zeitspalte wird für A nicht behauptet.

Die zwei maßgeblichen verrauschten Kubik-Fehlerpaare in B stimmen mit den
historisch aufgezeichneten zwölfstelligen Werten überein. Der fehlende
`CalculusConfirmationData.java`-Originaltext wurde jedoch aus dem
Originalprotokoll rekonstruiert. Weder diese Übereinstimmung noch die zwei
neuen Replays beweisen seine Originalblob-Identität oder einen zeilenweisen
Vergleich der gesamten verlorenen ursprünglichen B-Ausgabe.
[Wiederherstellungsbericht](RECOVERY.md)

FAIR wurde am selben Quellstand zweimal ausgeführt. Die
[Prüfquittung](portfolio/results/verification.json) bestätigt sämtliche
zeitunabhängigen Felder beider neuen Läufe und alle fünf historischen
Tabellenhashes für Kandidaten, externe Fehler, Entscheidungen,
Auswahlbewertungen und Paarungen. Die ursprünglichen Python-TSVs hatten
CRLF; der historische Hashvergleich berücksichtigt nur diese deklarierte
Zeilenendendarstellung. Das [neue Archiv](portfolio/README.md) erhält alle
vollständigen Dateien und neue Zeitmessungen. Die individuellen historischen
Zeiten sind weiterhin verloren. Der Evidenzcommit ist `7dd0bdc`.

Das A-Protokoll wurde historisch in `7425c185a`, sein Runner in `3ba56f7ed`
festgelegt; B-Protokoll und -Runner in `d88deab94` und `d1268e9a4`.
Diese alten lokalen Commitangaben und die folgenden Originalhashes sind
historische Provenienz, keine derzeit verfügbare vollständige Originalkopie.

| Verlorene historische Originaldatei | Datenzeilen | SHA-256 |
| --- | ---: | --- |
| `calculus-v1-output.tsv` | 420 | `56c8ce411aa87986beae98e609b8e9d70749091b023dc11b5835c35f9dfdf3d4` |
| `calculus-confirmation-output.tsv` | 120 | `89f98614d8ac76d1f084e3a901bea5c9b90299dbcd19607da852b61f5979a978` |
| `transfer-v3-output.tsv` | 80, zuzüglich Kalibrierungs-/Versionszeilen | `9873e6da5352949471c4765e6d0da7e57a3cf4042fd35d7dd1b57e9df4009a34` |
| `transfer-v3-replay.tsv` | 80, zuzüglich Kalibrierungs-/Versionszeilen | `c8c57f3e59f18e09199c07880de9a8f2817bcaece8b238a04c994af751f9021e` |


`ScientificAntiderivatives` besitzt einen eigenständigen mathematischen
Nutzen: unterstützte univariate portable Formeln lassen sich unter
expliziten Grenzen ein- oder zweimal integrieren. Einmaliges Integrieren
ergänzt eine Konstante, zweimaliges eine affine Freiheit. Der begrenzte
Regelsatz erhält Voraussetzungen und Pole; er ist kein vollständiges CAS,
kein multivariater Integrator und kein allgemeiner ODE-Löser.
Die Identität gilt auf geeigneten zusammenhängenden Intervallen unter
Binary64-Koeffizientenrundung. Eine spätere freie Originaldatenanpassung
erzeugt einen neuen numerischen Vorschlag und zertifiziert nicht weiter
die ursprüngliche Differentialidentität. Die Produktionsübernahme dieses
Bausteins wird daher durch direkt geprüfte mathematische Verwendbarkeit
begründet, nicht durch einen erfundenen Suchgewinn sämtlicher Kalkülarme.

Die Produktion exponiert aus dieser Kalkülarbeit ausschließlich
`ScientificAntiderivatives` und `LogIntegralEquationCandidates`.
Die vollständigen Ableitungs- und
`ScalarIntegralSearch`-Prototypen bleiben unter
`docs/research/validated-strategies/src/test/java` mit dem ausdrücklichen
Maven-Profil `calculus-research` reproduzierbar. Die Mathematik liegt im
Mathematikmodul. `RegelsucheDiscovery.integrateEquation` und
`RegelsucheDiscovery.logIntegralCandidateProvider` delegieren zentral;
[ausführbare SDK-Beispiele](README.md) zeigen die Nutzung. Die Produkt-JARs
bestätigen die tatsächliche Abgrenzung. Numerische Korrekturen des
Ableitungsprototyps sind oben offengelegt; die Schlussfolgerungen beruhen
auf dem neu qualifizierten Stand.

### Abschließender Integrationsnachweis

Die lokale Produkt- und Forschungsqualifikation ist ausgeführt. Die
[Qualifikationsquittung](qualification/qualification-receipt.json) und der
[Detailbericht](qualification/README.md) binden den geprüften Stand
`06d2e85387b64d3931f26bfa404f732ba954d0fa` an konkrete Quellen, Befehle und
Ergebnisdateien. Spätere Änderungen müssen hinsichtlich dieses Nachweises
separat eingeordnet werden.

| Gegenstand | Ausgeführter Nachweis |
| --- | --- |
| Mathematik und SDK | 58 gezielte Produktionstests und 32 gezielte Forschungstests bestanden, insgesamt 90, ohne Fehler. Strenge Produktions-/Testkompilierung gehört zur Qualifikation; Logs im [Kalkülarchiv](calculus-results/README.md). |
| Produktions-/Prototypvergleich | `LogIntegralPrototypeEquivalenceTest` ist Teil der Forschungsqualifikation; die übernommene Log-Integralimplementierung wird gegen den Forschungsweg geprüft. |
| Kalkülstudien | A und B je zweimal erfolgreich ausgeführt: vier Studienausführungen, 1080 Rohzeilen insgesamt; vollständige Scores, Formeln, Zähler und jeweilige Zeiten archiviert. |
| Transferstudien | Zwei erfolgreiche Studienausführungen im getrennten Rekonstruktionsbranch; 80 Zeilen je Lauf, 880/880 Nicht-Zeit-Felder gleich. Kein weiterer Produktionslerncode geändert. |
| Echte Produktartefakte | Normaler Maven-Paketbau erfolgreich mit `-DskipTests`; 11 echte Maven-Produkt-JARs, zusammen 4504 Klassen. Beide übernommenen Kalkülklassen sind enthalten; `DerivativeEquationCandidates`, `LocalPolynomialDerivatives`, `ScalarIntegralSearch` und `ScalarWeakBalance` sind in keinem Produkt-JAR enthalten. [Inventar](qualification/maven-production-artifacts.json) |
| Native Methodenkomplexität | Originaler Extractor und Repositoryreporter mit unveränderter Policy: 17 Hotspots, 0 Verletzungen, 0 aktive Ausnahmen. 4544 Java-Dateien und 35093 Methoden gemessen; die vorhandene native `/build/`-Regel schließt 72 getrackte Testquellen aus. [Report](qualification/hotspot-report/complexity-hotspot-report.md) |
| Unabhängiger Review | [Abschlussreview](REVIEW.md) und [Produkt-/Numerikreview](ADOPTION_REVIEW.md): PASS / APPROVED, keine offenen Befunde. Der Abschlussreview bestätigt zusätzlich alle 28 geänderten Java-Dateien gegen das Qualifikationsmanifest sowie Archive und deterministische Replays. |
| Veröffentlichung | [PRs #1638–#1641](PUBLICATION.md) sind offen und zum aufgezeichneten Zeitpunkt konfliktfrei. Alle vier veröffentlichten Git-Bäume stimmen exakt mit den lokalen geprüften Zusammenstellungen überein. |
| Noch offen | Gehostete Pflichtprüfungen, gegebenenfalls externe Reviewfreigaben, Retargeting der gestapelten PRs nach ihren Eltern und Merge. Diese Zustände werden nicht aus lokalen Tests abgeleitet. |

Der echte Maven-Paketbau ist vom vorherigen Testlauf getrennt. Der erste
Offline-Paketversuch konnte das noch nicht gecachte, bereits deklarierte
`maven-jar-plugin:3.5.1` nicht auflösen. Ein Online-Wiederholungsversuch über
die vorhandene Central-Konfiguration und unveränderte POM-Versionen bestand.
Die dabei übersprungenen Tests werden nicht als neu ausgeführt gezählt.
Der native Nachweis betrifft ausdrücklich den Methoden-Hotspot-Untercheck,
nicht den gesamten AI-Knowledge-Lifecycle, einen vollständigen Gradle-Lauf
oder eine gehostete CI. Keine Schwelle oder Ausnahme wurde dafür geändert.

Die aktuell ausgeführten Studienbefehle mit Java 25 und Maven 3.9.16 sind
in [README.md](README.md#forschung-lokal-nachrechnen) und im
[Archivnachweis](calculus-results/README.md) dokumentiert. Das Profil
`calculus-research` schaltet die Prototypen ausschließlich als Testquellen
zu; normale Produktartefakte behalten sie ausgeschlossen.

### Historische Portfolio-Prüfsummen für eine exakte Wiederherstellung

Die folgenden Werte wurden vor dem Runtime-Verlust aus dem vollständigen
`reproducibility.json` gelesen und die Zeilenpaare unabhängig verglichen.
Die fünf zeitunabhängigen Tabellen sind inzwischen durch die neuen
Ausführungen mit denselben historischen Hashes wiedergewonnen. Die alten
`runs.tsv`- und `stages.tsv`-Dateien enthalten individuelle Zeiten und
bleiben verloren; das aktuelle Archiv bewahrt dafür neue vollständige Läufe.
Für die Python-TSVs gelten hier die dokumentierten gespeicherten
LF-Bytes; die Original-CRLF-Hashes werden separat angegeben.

| Datei | Zeilen | Gespeicherter SHA-256, erster Lauf | Gespeicherter SHA-256, Replay |
| --- | ---: | --- | --- |
| `runs.tsv` | 126 | `11da72d6e67c054484b685da6cb108257ec696e6492bf1e15fc78c638603ad1c` | `4b24ad30c464d4212c964d7b1cbd56aa5e5c2d56187198d17f83085e2c73c314` |
| `candidates.tsv` | 14080 | `755e22c3c0f0571124ea01b217933ce47993b8592bd5910305cde737fb133ac0` | identisch |
| `external.tsv` | 14080 | `6610c110711cc6d465aa44f540b8bd3d3741111b5bf3c1e7b8614dac5a0a1904` | identisch |
| `stages.tsv` | 180 | `be077b112797fb0b5e99cbe01907e9315dc599ce877d69c175ade14a49d099dd` | `fea55cda1e5e15233f427c9b18c08bd194cc71a2ab7ac3933374e2af5c59404a` |
| `choices.tsv` | 630 | `6cdb399ab1d5b9cef00e5d63b170b23f6b0ea62e680553acb702e00ac61ab570` | identisch |
| `selection.tsv` | 630 | `747bb16841f0a0cddc3cdba4adc4fe94287f5bc22b0c2d52a2540d35faf43f72` | identisch |
| `pairs.tsv` | 54 | `96a4fa48fd211b0cb342007562fbe910b9f339451c779f9d3f1b07643f372f67` | identisch |

Original-CRLF-Hashes, jeweils für ersten Lauf und Replay identisch:

- `choices.tsv`: `5a775f5bfe1a90b8837e6aad6621c89dbd405ef5a96cd8052f7cef7c34353c0f`.
- `selection.tsv`: `6606f64c71aab08782427cb74c1cb4641054bb4c764c0f2e4b33c0111ba87e37`.
- `pairs.tsv`: `381a08b6c5efdbbcaa81166ad8c71ae139113b96fe14bf37af4324e04d6b39b4`.

Bei Laufzeilen ist nur `milliseconds`, bei Stufen nur
`callback_nanoseconds` vom damaligen Gleichheitsvergleich ausgeschlossen.
Alle übrigen Tabellen stimmen damals in sämtlichen gespeicherten Feldern
überein. Das vollständige [neue Archiv](portfolio/README.md) und seine
Qualifikationslogs sind vorhanden; es enthält neue Zeitmessungen und die
wiedergewonnenen zeitunabhängigen Daten, nicht die verlorenen historischen
individuellen Zeiten.

## Historischer Zahlenstand vor dem Runtime-Wechsel

Dieser Anhang bewahrt die vor dem Verlust unabhängig nachgerechneten
Aggregate und Einzelwerte. Er dokumentiert die damalige Messung, deren
vollständige Kalkül-/Transfer-Rohdateien weiterhin fehlen. Die aktuellen
Haupttabellen und neuen Archive oben sind davon getrennt. Bei der ersten
Ableitung betrug die historische verrauschte Oracleabdeckung 13/16 statt
der aktuellen 14/16; die ausgewählten Treffer und materiellen
Gewinn-/Verlustfälle sind unverändert.

### Historische materielle A-Einzelwerte

| Arm und Fall | Referenz-E | Neues E | Befund |
| --- | ---: | ---: | --- |
| `direct`, `log_trend`, 7919, Rauschen 0.02 | 0.01462739312 | 0.00224647907003 | Gewinn |
| `direct`, `exp_trend`, 7919, Rauschen 0.02 | 0.000122377195898 | 0.0000593247635677 | Gewinn |
| `direct`, `log_trend`, 2657, Rauschen 0.02 | 0.00140725449553 | 0.00850069542723 | Verlust |
| `direct`, `xlog_trend`, 2657, Rauschen 0.02 | 0.000796763940006 | 0.00190514336886 | Verlust |
| `derivative_2`, `exp_trend`, 7919, Rauschen 0.02 | 0.000122377195898 | 0.00131817492737 | Verlust |
| `derivative_2`, `power_exp`, 7919, Rauschen 0.02 | 0.000394251478947 | 0.00473949920396 | Verlust |
| `log_derivative`, `exp_quadratic`, 2657, sauber | 1.62993044426e-7 | 3.04260516664e-31 | Gewinn |
| `log_derivative`, `exp_quadratic`, 7919, sauber | 9.29085960952e-8 | 1.54673331307e-30 | Gewinn |
| `log_derivative`, `log_trend`, 2657, Rauschen 0.02 | 0.00140725449553 | 0.0126064176531 | Verlust |
| `log_integral`, `exp_quadratic`, 2657, sauber | 1.62993044426e-7 | 3.55605057609e-31 | Gewinn |
| `log_integral`, `exp_quadratic`, 7919, sauber | 9.29085960952e-8 | 1.37235116621e-30 | Gewinn |


### Historische Kalkülkosten

#### Historisches Panel A, jeweils alle 42 Aufrufe

| Arm | Innere AST-Auswertungen | Äußere gemeinsame AST-Auswertungen | Summe | Zeit, ms |
| --- | ---: | ---: | ---: | ---: |
| `baseline` | 0 | 0 | 0 | 230.228 |
| `direct` | 0 | 163567729 | 163567729 | 1549.441 |
| `derivative_1` | 74146770 | 10185754 | 84332524 | 907.031 |
| `derivative_2` | 77719092 | 30149722 | 107868814 | 1048.001 |
| `log_derivative` | 51678711 | 24032760 | 75711471 | 810.566 |
| `integral_1` | 3539232 | 30503372 | 34042604 | 498.666 |
| `integral_2` | 4825296 | 44173708 | 48999004 | 603.957 |
| `weak_1` | 3771864 | 30280786 | 34052650 | 526.062 |
| `weak_2` | 5057928 | 43001417 | 48059345 | 656.626 |
| `log_integral` | 2568816 | 31861236 | 34430052 | 427.100 |

#### Historisches Panel B, jeweils alle 30 Aufrufe

| Arm | Innere AST-Auswertungen | Äußere gemeinsame AST-Auswertungen | Summe | Zeit, ms |
| --- | ---: | ---: | ---: | ---: |
| `baseline` | 0 | 0 | 0 | 211.094 |
| `existing_outer` | 0 | 0 | 0 | 224.846 |
| `log_integral` | 2761488 | 44899166 | 47660654 | 586.637 |
| `existing_plus_log` | 2761488 | 44899166 | 47660654 | 601.819 |

Die Zusatzqualität der Kombination in B kostet also zusätzliche Such- und
Anpassungsarbeit. Die beobachtete Gesamtdauer steigt gegenüber
`existing_outer` von 224.846 auf 601.819 ms. Das ist kein Vergleich gleicher
FLOP-Zahlen und kein Geschwindigkeitsvorteil. Kurze JVM-Zeiten auf einem
geteilten Rechner rechtfertigen ohnehin keine allgemeine Latenzaussage.

Die endlichen Grenzen wurden in allen gespeicherten Zeilen eingehalten:
direkte Suche höchstens 4000000 zusätzliche AST-Auswertungen; Kalkülarme
höchstens 2000000 innere und 2000000 äußere je Aufruf. Der direkte Arm in A
verbraucht 8032 Kandidatenversuche und 7681 Anpassungsstarts über alle Fälle;
bei den Integral-/Schwacharmen gelangen je Aufruf höchstens acht Vorschläge
zum äußeren Fitter. Gleiche Obergrenzen erzeugen ersichtlich sehr
unterschiedlichen Verbrauch.

#### Historische zusätzliche Arbeit außerhalb der AST-Zähler

| Panel und Arm | Primitive-Knotenbesuche | Vorverarbeitungseinheiten | Erfasste lineare Systeme | Reservierte innere QR-Arbeit | Nicht unterstützte Primitive |
| --- | ---: | ---: | ---: | ---: | ---: |
| A `derivative_1` | 24862 | 166278 | 3024 | nicht separat erfasst | 644 |
| A `derivative_2` | 25863 | 166278 | 3024 | nicht separat erfasst | 666 |
| A `log_derivative` | 16993 | 110852 | 2016 | nicht separat erfasst | 407 |
| A `integral_1` | 14698 | 2480004 | 2117 | 13104576 | 112 |
| A `integral_2` | 17302 | 3103338 | 2117 | 21943872 | 112 |
| A `weak_1` | 14698 | 9737930 | 4180 | 5799552 | 112 |
| A `weak_2` | 17302 | 10356554 | 4180 | 10552704 | 112 |
| A `log_integral` | 9904 | 1615178 | 1356 | 8322048 | 84 |
| B `log_integral` | 9996 | 1736139 | 1472 | 8817408 | 80 |
| B `existing_plus_log` | 9996 | 1736139 | 1472 | 8817408 | 80 |


Die historischen Gesamtzeiten des FAIR-Panels waren 978.738 und 993.898 ms;
die historischen Selektorzeiten 118.594 und 121.141 ms. Neue Zeiten stehen
im Haupttext und im aktuellen Portfolioarchiv. Historische Transferzeiten
über je 16 Aufrufe: ohne Anbieter 219.972 ms, irrelevante Fragmente
721.841 ms, relevante gefrorene Fragmente 689.464 ms, kalibrierte
Prioritäten 747.109 ms, direkte Rekursion 553.462 ms. Die historische
Kalibrierung benötigte zusätzlich 857.047 ms und 11999977
AST-Auswertungen. Diese Zeitaggregate sind erhaltene Aufzeichnungen;
individuelle historische Zeitzeilen wurden nicht erfunden.

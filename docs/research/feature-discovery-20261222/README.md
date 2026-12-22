# Regelsuche · 22 zusätzliche Treffer auf den 444 historischen Problemfällen

22. Dezember 2026 · Lokaler Folgeversuch zum [Grenzwertvergleich](../tail-selection-20261221/README.md) auf Basis von [#1787](https://github.com/carstenartur/Regelsuche/commit/4835d91f35c9b6a3c4e5d92564b48c837277f5dc)

**Die neue Suche löst acht der 25 Extremfälle und 14 weitere Aufgaben.** Auf den 444 Fällen bleibt bei 422 Aufgaben der exportierte Ausdruck identisch. Bei den übrigen 22 sinkt der Fehler jeweils bis in die Treffertoleranz. Die Gewinne verteilen sich auf zehn Aufgabenfamilien. Die 444 Fälle hatten im früheren Lauf von `translated` keinen passenden Eintrag in der Rangliste. Die Ausgangswerte stammen aus dem jüngsten lokalen Vergleich mit `AdaptivePortfolio.robust` und `TailSelection`.

| Kriterium | Bisher | Neue Suche | Gewonnen | Verloren |
|---|---:|---:|---:|---:|
| Numerisch richtig | 38 | 60 | 22 | 0 |
| Symbolisch anerkannt | 3 | 9 | 6 | 0 |
| Extremfälle | 25 | 17 | 8 beseitigt | 0 neu |
| Fälle mit nichtendlichem Export | 8 | 7 | 1 beseitigt | 0 neu |

Ein strenger numerischer Treffer verlangt für jeden externen Punkt eine endliche Vorhersage und einen Fehler von höchstens `1e-8 + 1e-6 * abs(y)`. Der skalierte RMSE teilt den RMSE durch den maximalen Abstand der Trainingsziele von ihrem Median, mindestens 1e-12. Als extrem zählt ein nichtendliches Ergebnis oder ein skalierter RMSE über einer Million. Bei winziger Trainingsstreuung kann der skalierte RMSE trotz bestandener Punkttoleranz über eins liegen. Die symbolische Prüfung des Benchmarkautors akzeptiert auch konstante Differenzen oder Faktoren. Sie ist zeitbegrenzt und keine allgemeine Identitätsprüfung.

## Was in den 25 Extremfällen passiert

Bei 24 Fällen liegt jeder externe Prüfpunkt in mindestens einer Koordinate außerhalb der Trainingsgrenzen. Beim übrigen Fall sind es 92,97 %. Elf Fälle haben im Training ausschließlich Zielbeträge unter 1e-10. Die Referenzen wurden zur Entwicklung und zur nachträglichen Diagnose eingesehen. Die neuen Bausteine orientieren sich an diesen Strukturen. Die ausführbare Suche erhält ausschließlich Messdaten und die bisherigen Lernregeln. Weder Aufgabenkennung noch Referenzformel steuern die Suche.

| Familie | Fälle | Neu gelöst | Befund |
|---|---:|---:|---|
| syneq_2988 | 3 | 3 | Nach Abspaltung von x·exp(−x) bleiben zwei Terme aus Wurzeln, Quotienten und Kosinus. |
| syneq_2744 | 2 | 2 | Das gedämpfte Signal wird nach Skalierung affin in einer Potenz. |
| syneq_4759 | 1 | 1 | Nach Entdämpfung erkennt die Suche drei Summanden und einen konstanten Versatz. |
| syneq_764 | 1 | 1 | Vierte Wurzeln und Quotienten ersetzen die bisher nichtendliche Vorhersage. |
| syneq_594 | 1 | 1 | Drei Terme kombinieren Logarithmus und Kosinus. |
| syneq_321, syneq_157 | 3 | 0 | Die Trainingsziele sind jeweils konstant −1 oder 0. Die beobachteten Werte legen die Fortsetzung nicht fest. |
| oeis_506 | 2 | 0 | Die passende verschachtelte Potenz wird erzeugt. Bei zwei oder drei verschiedenen Zielwerten gewinnt eine andere Interpolation. |
| syneq_3258, syneq_3278 | 4 | 0 | Exponentialterme in zusammengesetzten Nennern erfordern mehr als einen multiplikativen Exponentialfaktor. |
| syneq_2962, syneq_5136 | 2 | 0 | Große externe Ausschläge bei Nennerdifferenzen und verschachtelten Exponentialtermen. |
| livermore_16, syneq_1248, syneq_1386, syneq_254, syneq_2708, syneq_4217 | 6 | 0 | Der bisherige Export bleibt nichtendlich. Der neue Generator liefert keine passende Alternative für die gekoppelten Wurzeln, trigonometrischen Terme und Quotienten. |

Die Einzelwerte stehen in `extremes.tsv`. Insgesamt kommen drei Treffer pro Familie bei syneq_2744, syneq_2988, syneq_4120, syneq_4902, syneq_594 und syneq_764 hinzu. Je ein weiterer Treffer entfällt auf oeis_506, syneq_1146, syneq_4759 und syneq_4914. Symbolisch anerkannt werden die sechs zusätzlichen Lösungen aus syneq_4120 und syneq_594.

## Suchverfahren und Budget

`AdaptivePortfolio.sparse` erzeugt mit `SparseEnvelope` eine zusätzliche Hypothese. Eine Tabelle indiziert Differenzen der Termwerte auf vier Anpassungszeilen. So lässt sich zu einem oder zwei Summanden ein fehlender Term finden. Den Versatz bestimmt die Suche danach und prüft jede vorgeschlagene Formel auf allen Anpassungszeilen. Für ganzzahlige Folgen prüft sie auch verschachtelte Potenzen. Bei sehr kleinen Zielwerten sucht sie eine Exponentialfunktion, die die Spannweite der logarithmischen Amplituden verkleinert. Im reskalierten Raum prüft sie kurze Summen und gewichtete Potenzen. `selectSparse` kann bei winzigen Zielwerten ein bereits bewertetes Modell mit besserer relativer Übereinstimmung wählen. Die bisherige absolute Toleranz akzeptiert dort sogar eine durchgängige Nullvorhersage.

Alle Varianten haben pro Fall dieselben Grenzen von 768 Kandidaten, getrennt je 20 Millionen Arbeitseinheiten für Erzeugung und Anpassung, 100.000 Prüfungen für die Auswahl und 30 Sekunden Suchfrist. Die neue Suche entnimmt der gemeinsamen Vorauswahl höchstens 1/12 des Erzeugungsbudgets, bei sehr kleinen Antworten höchstens 1/8. Die Daten für die externe Prüfung werden erst nach der Auswahl eingelesen. Pro JVM gelten ein aktiver Prozessor und 420 MiB Heap.

| Tatsächlicher Verbrauch für 444 Fälle | Bisher | Neu |
|---|---:|---:|
| Erzeugung | 7.714.460.406 | 7.747.083.691 |
| Anpassung | 1.028.207.482 | 1.030.906.192 |
| Auswahlprüfungen | 480.950 | 469.436 |
| Summierte Suchzeit | 733,1 s | 938,1 s |

Die Grenzen sind gleich. Die Erzeugung verbraucht 0,42 % mehr gezählte Arbeit, die Anpassung 0,26 % mehr. Die summierte Suchzeit stieg um rund 28 %. Die Läufe erfolgten unter unterschiedlicher paralleler Last. Daraus lässt sich keine isolierte Laufzeitwirkung ableiten. Alle 444 Suchen und die 128 Zusatzsuchen endeten regulär.

## Varianten und Kontrollen

| Lokaler Entwicklungslauf | Numerische Treffer | Gewinne / Verluste | Extremfälle |
|---|---:|---:|---:|
| Vor den Quotientenstufen | 52 | 15 / 1 | 22 |
| Anteil aus der Residuenverfeinerung | 52 | 15 / 1 | 22 |
| Ausschließlich ungenutztes Budget | 46 | 8 / 0 | 24 |
| Anteil aus der gemeinsamen Vorauswahl | 53 | 15 / 0 | 23 |
| Zusätzlich reskalierte Potenzsuche und relative Prüfung | 60 | 22 / 0 | 17 |

Die Varianten sind aufeinanderfolgende Entwicklungsschritte, keine isolierten Wirkungsnachweise. Die ersten beiden verlieren syneq_3374. Die verbleibenden drei erhalten alle bisherigen Treffer. Kein Ergebnis kombiniert nachträglich die jeweils besten Vorhersagen mehrerer Läufe.

Auf 128 weiteren öffentlichen Aufgaben aus 64 anderen Familien bleibt jeder gewählte Ausdruck unverändert. Damit bleiben 42 numerische Treffer, 20 symbolische Treffer und acht Extremfälle. Für die 22 neuen Lösungen wurden je 4.096 Eingabevektoren durch unabhängiges Ziehen aus den beobachteten externen Spalten erzeugt. Alle 90.112 Referenzwerte sind endlich und alle Vorhersagen erfüllen die Toleranz. Diese Prüfung verwendet dieselben Familien und Wertebereiche. Eine allgemeine Verbesserung auf unbekannten Familien oder ein neuer privater Wettbewerbswert ist damit nicht belegt.

## Reproduktion

Unter Linux mit Java 25, Maven und den [Python-Abhängigkeiten](../dynamic-residual-20261221/replay/requirements.txt) im gepatchten Checkout `bash docs/research/feature-discovery-20261222/reproduce.sh` ausführen. Die Ausgabe nennt das Arbeitsverzeichnis. Der vollständige Ablauf erzeugt den Vorgängerlauf neu. Die lokale Auswertung verwendete die archivierten Vorgängerergebnisse und übernahm Bewertungen nur bei gleicher Kennung und identischem Ausdruck. Die neuen Formeln wurden erneut exportiert und geprüft. Ein zweiter Durchgang mit einem Symbolprozess statt vier bestätigt die Einzelentscheidungen. Die 66 gezielten Maven-Tests liefen ohne Fehler oder Auslassungen. Die Wahl der 444 Fälle erfolgt über das archivierte Ranglistenprotokoll.

`comparison.tsv` enthält die gepaarten Einzelwerte. `stress.tsv` dokumentiert die zusätzlichen Kombinationen. Die Rohdateien `partNN.tsv` enthalten in Spalte 5 den Verbrauch der neuen Stufe, in Spalte 22 die gewählte Formel und in Spalte 29 den Vorschlag oder einen Strich. Spalten 13 bis 17 beschreiben den Ausgangspunkt der Auswahl innerhalb dieses Laufs. Zum Vergleich mit dem Vorgänger dient ausschließlich die separat gespeicherte Basislinie.

Implementierung und Auswertung mit OpenAI Codex.

### Integrationshinweis

Das gemeinsame Stufenprotokoll enthält den Aufwand der Summensuche im Zähler `joint`. Der Aufruf `sparseWork()` weist dessen Teilbetrag aus. Wer beide Werte addiert, zählt die Summensuche doppelt. Die dynamische Simulation kopiert die Ausgabe des Basismodells, damit wiederverwendete Puffer getrennte Reihen und Störproben nicht überschreiben. Diese Integrationskorrekturen ändern die Suchbudgets nicht.

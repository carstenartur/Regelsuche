# Symbolische Rekonstruktion unter einem CPU-Limit je Aufgabe

Die drei vollständigen Vergleiche auf [64dbabb](https://github.com/carstenartur/Regelsuche/commit/64dbabb53e6b5943f3d445941ab1f51ba17d76a9) von PR #1811 liefern einen kleinen, wiederholbaren Vorteil. Die Java-Erweiterungen bleiben optional. Die Messungen betreffen den experimentellen Aufruf der Suchstufen. Die Standardkonfiguration bleibt unverändert.

| Panel | Lauf | Kontrolle | Mit Schutz | Neu | Verloren | CPU-Limit gesamt in s | Genutzt in s |
|---|---:|---:|---:|---:|---:|---:|---:|
| ERBench | 1 | 3452 | 3457 | 5 | 0 | 1796,95 | 1661,46 |
| ERBench | 2 | 3452 | 3456 | 4 | 0 | 1671,59 | 1534,73 |
| ERBench | 3 | 3450 | 3453 | 3 | 0 | 1599,73 | 1464,37 |
| Blind | 1 | 522 | 529 | 7 | 0 | 355,55 | 328,04 |
| Blind | 2 | 520 | 526 | 6 | 0 | 366,59 | 339,76 |
| Blind | 3 | 519 | 526 | 7 | 0 | 341,77 | 314,86 |

## Wie belastbar ist der Zuwachs?

Jeder Durchgang beginnt mit allen 10.000 lokalen ERBench-Aufgaben und denselben 1.152 neu erzeugten Blindaufgaben in geänderter Reihenfolge. Die 32 Schablonen liefern je zwölf Aufgaben pro Rauschstufe (0, 0,001 und 1 Prozent). Die Zielwerte und Formeln der internen Blindstichprobe wurden erst nach Festschreiben aller drei Vorhersagedateien zur Wertung herangezogen. Die Formeltexte stimmen mit keinem der 1.152 Texte der Vorserie überein. Ähnliche Familien oder algebraische Äquivalenz bleiben möglich. Die drei Durchgänge messen Wiederholbarkeit auf denselben Aufgaben. Sie sind keine drei unabhängigen Stichproben.

Die mittlere lokale symbolische Recovery steigt bei ERBench von 34,513 auf 34,553 Prozent. Drei zusätzliche Aufgaben gelingen in jeder Wiederholung, auf dem Blindpanel sind es sechs. Der Vergleich erfolgt paarweise je Aufgaben-ID. Alle 32 zusätzlichen Treffer über die sechs Tabellenzeilen liegen innerhalb des jeweiligen Zeitlimits und bestehen auch die zusätzliche algebraische Prüfung. Die symbolische Wertung akzeptiert konstante Differenzen und konstante Faktoren ungleich null. Ein exakter numerischer Nachbau ist damit nicht garantiert. Bei der separaten numerischen Prüfung gingen auf ERBench 3, 4 und 3 Treffer verloren. Im dritten Durchgang fehlen gegenüber der älteren Archivmessung oeis_98, oeis_2696 und oeis_2965 auch bei der aktuellen Kontrolle. Das Ergebnis gilt lokal und ist keine Wettbewerbswertung.

## Welche Änderungen tragen dazu bei?

1. Die Inselstrategie bleibt bei einer Variablen mit weniger als 24 verschiedenen Stützstellen aktiv.
2. Andernfalls kann die für diese Aufgabe freie CPU-Zeit an die nächste Suchstufe gehen. Es gibt keinen Übertrag auf andere Aufgaben.
3. Das Verfahren überprüft das Kandidatenarchiv und schützt eine bereits genaue Trainingsvorhersage vor einer Ersetzung. Der Herausforderer muss den größten skalierten Fehler wenigstens halbieren. Die Schutzregel greift nach der Inselentscheidung.
4. Eine schwache Oszillatorgleichung verlagert die Differenzen auf die Gewichte. Ein robuster eigenständiger Vorteil unter Rauschen ist noch offen.
5. Paarweise kombinierte und rekursiv aufgebaute Teilbäume konkurrieren mit Potenzen und den bisherigen Modellen. Alle zwölf zusätzlichen ERBench-Treffer über drei Läufe stammen aus der paarweisen Kombination. Auf dem Blindpanel kommen auch rekursive Lösungen und eine bereits durch die Auswahl der Inselstufe verbesserte Vorhersage hinzu.
6. Der Treiber berechnet die Grenze aus der Thread-CPU-Zeit der jeweiligen Kontrolle und prüft während der Suche die verbleibende Zeit. Die Weglassversuche in Lauf eins untersuchen die Stufen vor der abschließenden Schutzregel bei mindestens 150 Mikrosekunden Restzeit. Ihre Differenzen sind nicht additiv. Ohne abschließenden Schutz gehen gegenüber der Kontrolle 13, 11 und 14 symbolische ERBench-Treffer verloren.

Die CPU-Grenzen sind gleich, der tatsächliche Verbrauch ist verschieden. Identische Teilberechnungen werden gemeinsam ausgeführt und beiden Seiten zugerechnet. Gemessen werden die Suchabschnitte und die Java-Schutzentscheidung. Dateizugriffe, Export, Wertung, separate Weglassversuche und JVM-Hintergrundarbeit sind ausgenommen. Die kooperative Zeitprüfung kann eine laufende Operation erst bei der nächsten Abfrage stoppen. Über 33.456 Vergleiche wurden 167 Überschreitungen mit zusammen rund 0,205 CPU-Sekunden erfasst. Kein verspäteter Zusatzvorschlag wurde übernommen. Die Summe der erfassten Suchzeiten sank von 6.132,19 auf 5.643,22 CPU-Sekunden. Ein Vergleich bei exakt identischem Verbrauch zweier unabhängiger Prozesse steht aus.

## Vorserie und Grenzen

Die frühere Serie auf bfadca5 prüfte drei weitere Male alle ERBench-Aufgaben und ein eigenes internes Blindpanel. Die Schutzregel wurde im Verlauf der Auswertung ergänzt. Sie lieferte vier neue ERBench-Treffer je Durchgang ohne paarweise Verluste und 17, 17 und 18 neue Blindtreffer bei 0, 1 und 0 Verlusten. Erst danach wurden Regel und Behandlung wiederholter Stützstellen für die Kontrollserie festgelegt. Abgebrochene lokale Teilmengen unter Speicher- und Zeitdruck wurden vor der Auswertung vollständig neu berechnet. Die Kontrollen prüfen Vollständigkeit, Eindeutigkeit, Trainingszuordnung, Fristen und Prüfsummen. Der fokussierte Java-Testlauf auf dem geprüften Stand bestand alle 218 Tests. Spätere Änderungen an #1811 gehören nicht zu dieser Messung.

Die geringe absolute Verbesserung rechtfertigt noch keine allgemeine Aktivierung oder neue Einreichung. Als nächster Vergleich bietet sich die paarweise Teilbaumsuche mit Schutz gegen die gesamte Erweiterung an.


## Nachtrag zur Herkunft und Evidenzgrenze · 28. Dezember 2026

Die projektweite [KI-Offenlegung und Herkunftsrichtlinie](../../ai-use.md) gilt auch für diesen [Bericht im integrierten Stand](https://github.com/carstenartur/Regelsuche/blob/cea908b853b36757c88caaa66f410faaa1405e77/docs/research/search-windows-20261227/README.md) und den zugehörigen [PR #1813](https://github.com/carstenartur/Regelsuche/pull/1813). Die artefaktspezifische Aufteilung menschlicher und KI-Beiträge an Implementierung, Versuch und ursprünglichem Bericht ist in den geprüften öffentlichen Unterlagen nicht dokumentiert. Dieser Nachtrag selbst wurde mit generativer KI erstellt. Die erfolgreiche [reguläre PR-CI](https://github.com/carstenartur/Regelsuche/actions/runs/52318216004) ist automatisierte technische Verifikation, keine unabhängige menschliche Begutachtung. Eine solche Begutachtung ist für diesen Bericht nicht dokumentiert.

Der öffentliche [Vergleichsdatensatz](https://github.com/carstenartur/Regelsuche/blob/cea908b853b36757c88caaa66f410faaa1405e77/docs/research/search-windows-20261227/comparison.csv) enthält sechs aggregierte Zeilen. Beim lesenden Konsistenzabgleich am 28.12.2026 stimmen alle sechs Identitäten zwischen Trefferzahländerung und Gewinnen minus Verlusten. Die Summen sind 32 symbolische Gewinne, null paarweise symbolische Verluste, 6.132,1931 CPU-Sekunden Grenzwert, 5.643,2151 gemessene CPU-Sekunden und 167 Überschreitungen mit 0,204711 CPU-Sekunden insgesamt. Drei Verluste gegenüber dem älteren Archiv sind separat ausgewiesen. Diese Aggregate belegen weder die Gleichheit des tatsächlichen Rechenverbrauchs noch einen vollständigen Replay; sie ersetzen keine unabhängige Stichprobe. Die vertraulichen Versuchsdaten und Einzelvorhersagen wurden nicht eingesehen. Die numerischen Verluste des ursprünglichen Berichts bleiben ausdrücklich bestehen.

Der ursprüngliche Bericht und sämtliche CSV-Messwerte bleiben unverändert. Dieser Nachtrag ändert keine historische Veröffentlichung oder externe Metadaten und enthält keine neue Messung.

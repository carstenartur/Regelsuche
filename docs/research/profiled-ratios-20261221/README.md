# Regelsuche · Freie Skalen, rekursive Nenner und Randvalidierung

21. Dezember 2026 · Lokaler Versuch auf Grundlage von [PR #1774](https://github.com/carstenartur/Regelsuche/pull/1774) und drei lokalen Folgeschritten.

**Empfehlung** Die neuen Verfahren bleiben optional. Zwei zusätzliche historische Treffer bei 444 Aufgaben entsprechen einem Zuwachs von 0,45 Prozentpunkten. Der Aufwand steigt und die großen Fehler nehmen am 95. Perzentil zu. Für eine erneute Wettbewerbseinreichung reicht der Befund nicht aus.

| Gruppe | Referenz | Vor Randprüfung | Endauswahl | Rangliste mit Treffer | Gewinne | Verluste |
|---|---:|---:|---:|---:|---:|---:|
| Historische Problemfälle | 18/444 | 20 | 20 | 21 | 2 | 0 |
| Frühere Testfamilien | 64/80 | 64 | 64 | 64 | 0 | 0 |
| Frühere Kontrollgruppe | 21/40 | 21 | 21 | 21 | 0 | 0 |
| Frühere Zusatzfamilien | 30/48 | 36 | 36 | 36 | 6 | 0 |
| Neue Aufgaben | 0/48 | 30 | 30 | 30 | 30 | 0 |

Die ersten vier Gruppen enthalten dieselben Aufgaben wie der vorangegangene Versuch. Die letzte Gruppe ist neu. Ein Treffer verlangt die Einhaltung der numerischen Schwelle an allen externen Punkten. Er belegt keine symbolische Identität. Die Spalte zur Rangliste zählt Aufgaben mit mindestens einem Treffer unter allen bewerteten Modellen.

## Wo die zwei historischen Treffer entstehen

- **syneq_3374** hatte bisher keinen passenden Ranglisteneintrag. Der neue Quotient enthält x₀, log(x₀), ihr Produkt und eine zweite Eingangsgröße im Nenner. Der relative Normfehler fällt von 0,000401 auf 0,000000225.
- **syneq_4620** hatte bereits passende Einträge. Die erweiterte Suche liefert einen ausgewählten Ausdruck mit sin(√x₀) im Nenner. Die bisher zwei verfehlten Prüfpunkte entfallen. Der relative Normfehler sinkt von 3,12 · 10⁻⁸ auf 2,21 · 10⁻⁹. Beide neuen Treffer stehen bereits vor der zusätzlichen Randprüfung fest.
- **syneq_1142** hat jetzt eine passende Formel in der Rangliste. Die gewählte Formel verfehlt 49 Prüfpunkte. Das ist der einzige verbleibende historische Auswahlfehler unter den 21 Ranglisten mit Treffer.

Damit sinkt die Zahl der Ranglisten ohne passende Formel von 425 auf 423. Die Randprüfung wechselt bei 24 Aufgaben die Auswahl. Der relative Normfehler sinkt dabei 14-mal und steigt 10-mal. Der gesamte Versuch verbessert den Normfehler bei 32 Aufgaben und verschlechtert ihn bei 17. Das 95. Perzentil nach aufsteigender Sortierung am Rang 422 steigt von 10,16 auf 11,17. Die Zahl der nicht endlichen Einzelprognosen liegt bei 862 von 79.616.

## Kosten der historischen Suche

| Verbrauch | Referenz | Erweitert | Zunahme |
|---|---:|---:|---:|
| Generierungseinheiten | 6.109.716.931 | 6.898.744.531 | 12,91 % |
| Knotenbesuche beim Fit | 670.616.441 | 915.120.425 | 36,46 % |
| Zusätzliche Intervallprognosen | 0 | 56.041 | — |

291 zusätzliche Vorschläge gelangten zur weiteren Prüfung. Der Vergleich zeigt den Nutzen beim Ausschöpfen freier Kapazität. Eine höhere Effizienz pro Recheneinheit ist damit nicht belegt.

## Neue Testfamilien

| Gruppe | Referenz | Vor Randprüfung | Endauswahl | Rangliste mit Treffer | Gewinne | Verluste |
|---|---:|---:|---:|---:|---:|---:|
| Sinus mit freier Frequenz | 0/6 | 6 | 6 | 6 | 6 | 0 |
| Kosinus mit freier Frequenz und Wurzel | 0/6 | 6 | 6 | 6 | 6 | 0 |
| Exponent mit freier Skala | 0/6 | 6 | 6 | 6 | 6 | 0 |
| Dritter Nennerterm cos(z) | 0/6 | 6 | 6 | 6 | 6 | 0 |
| Dritter Nennerterm √(z + sin(z)) | 0/6 | 6 | 6 | 6 | 6 | 0 |
| Gekoppelte Argumente mit tanh | 0/6 | 0 | 0 | 0 | 0 | 0 |
| Gaußrauschen | 0/6 | 0 | 0 | 0 | 0 | 0 |
| Gaußrauschen und Ausreißer | 0/6 | 0 | 0 | 0 | 0 | 0 |

Bei allen 18 Aufgaben mit freier Frequenz oder Skala und allen zwölf Aufgaben mit einem dritten Nennerterm gelingt die Rekonstruktion innerhalb der numerischen Schwelle. Auf den früheren 168 Kontrollaufgaben kommen sechs Treffer hinzu, alle aus der Gruppe mit Frequenzen zwischen den Rasterwerten. Zwölf weitere, nach der Korrektur erzeugte Nenneraufgaben bestätigen den Effekt mit 12 von 12 gegenüber 0 von 12.

## Rauschen und Ausreißer

Median des externen relativen Normfehlers über sechs Aufgaben. Die letzten beiden Spalten vergleichen den vollständigen Ansatz direkt mit derselben Suche ohne iterative Gewichtung. Kleinere Fehler sind besser.

| Gruppe | Referenz | Ohne Gewichtung | Mit Gewichtung | Besser | Schlechter |
|---|---:|---:|---:|---:|---:|
| Gaußrauschen | 0,014333 | 0,0015605 | 0,0019892 | 2 | 4 |
| Gaußrauschen und Ausreißer | 0,098604 | 0,098604 | 0,11978 | 0 | 1 |

Die iterative Gewichtung verbessert zwei der zwölf verrauschten Aufgaben, verschlechtert fünf und lässt fünf unverändert. Bei Gaußrauschen liegt die beste Medianleistung bereits ohne diesen Schritt vor. Bei Ausreißern steigt der Medianfehler mit Gewichtung sogar über den der Referenz. Die Gewichtung bleibt experimentell.

## Was den bisherigen 425 Fehlschlägen gemeinsam ist

Die Aufgaben verteilen sich auf 166 Referenzfamilien. 316 enthalten eine Division mit variablem Nenner oder eine entsprechende negative Potenz. 194 enthalten Funktionsaufrufe im Nenner, 149 mehrere syntaktisch verschiedene Nenner und 60 eine Division innerhalb des Nenners. In 67 Fällen steht eine Division im Argument einer Funktion. 268 wiederholen mindestens einen nichttrivialen Teilbaum.

In 285 bisherigen Gewinnern fehlt mindestens ein Funktionsname der Referenz, besonders häufig die Wurzel (146) oder der Logarithmus (123). In 40 fehlt eine verwendete Eingabe. Die nächste Suche sollte deshalb mehrere getrennte Nenner mit gemeinsamen Zwischenwerten erproben und die zusätzlichen Fits nur bei klarer Verbesserung im Vorversuch zulassen. Der Vergleich sollte erneut alle bisherigen Treffer und die großen Fehler einschließen.


## Wie die fünf Änderungen zusammenspielen

Die Aufrufstelle steht in NextRun.java. AdaptivePortfolio.profiled aktiviert die Erweiterung ausdrücklich. Alle bisherigen Konstruktoren bleiben erhalten. Die gelernte Grammatik erhält zuerst höchstens 5 % der Generierung. Danach folgen gemeinsame Gleichungssysteme, rekursive Zerlegung und inverse Suche mit Budgetübertragung, vertiefte Suche und die bisherige Quotientenstufe. Die Suchmaschine validiert die bewertbaren Modelle vor der Kürzung nach Formelfamilien.

1. **Freie Skalen.** Für u aus Sinus, Kosinus oder Exponentialfunktion von k·x und v aus einer Rohkoordinate oder ihrer Wurzel passt das Verfahren die linearen Parameter gemeinsam an. Die Suche prüft zuerst diskrete Startwerte. Danach verschiebt sie k in beide Richtungen und halbiert die Schrittweite, wenn keine Richtung hilft. Es gilt 0,02 < k ≤ 4. Die Skala wird auf höchstens 24 Anpassungszeilen optimiert. Ein erneuter QR-Fit prüft die Koeffizienten auf allen Anpassungszeilen.
2. **Erweiterte Nenner.** Die Form (a + bu + cv + duv) / (1 + eu + fv + gw) teilt u und v zwischen Zähler und Nenner. Die Suche erweitert w in zwei Stufen, etwa von z über sin(z) zu √(z + sin(z)). Die umgestellten Gleichungen enthalten die Spalten −yu, −yv und −yw. Die Bewertung verwendet wieder den ursprünglichen Quotienten. Die beiden Suchpfade halten getrennt bis zu zehn Strukturen vor. So verdrängen ähnliche Nenner die Startwerte der kontinuierlichen Optimierung nicht. Beide Pfade konkurrieren um einen Vorschlag. Freie Skalen und der zusätzliche dritte Nennerterm werden in dieser Version getrennt optimiert. Die Suche bleibt reihenfolgeabhängig.
3. **Randintervalle.** IntervalSelection prüft für jede Eingabespalte alle zurückgehaltenen Zeilen unterhalb und oberhalb der Anpassungswerte, jeweils ab zwei Punkten. Die Messwerte stammen aus der bestehenden internen Validierung. Es gibt keine zusätzliche unabhängige Stichprobe für diese Entscheidung. Ein Wechsel erfordert höchstens 20 % Mehrfehler im schlechteren der beiden normalisierten Validierungsmaße nach Wurzelziehen und über 15 % Verbesserung beim schlechtesten Intervall-RMSE. Bei nahezu exakter interner Lösung entfällt die Nachprüfung. Nur für ungruppierte Daten mit der ursprünglichen Zeilenreihenfolge vorgesehen.
4. **Robuste Schätzung.** Die Vorauswahl ignoriert beim Fehler die größten 10 % der absoluten Abweichungen, abgerundet. Bis zu sechs gewichtete Neuschätzungen verwenden Huber-Gewichte aus dem Median der absoluten Residuen. Eine Verbesserung muss sich in Vorwärtsrichtung zeigen. Auch ein leicht verrauschtes Original kann neben der regulären Neuanpassung validiert werden. Im Kontrolllauf plain entfällt nur die iterative Gewichtung. Der getrimmte Fehler und die anderen Änderungen bleiben aktiv.
5. **Strukturdiagnose.** Ein separates Python-Programm untersucht die Syntaxbäume der Referenzen und der bisher ausgewählten Modelle. Es läuft außerhalb der Suche. Die Gruppen in groups.tsv sind disjunkt. Die Merkmale in motifs.tsv überschneiden sich. Ein fehlender Operator kann auch durch eine algebraisch gleichwertige Darstellung erklärt werden. Die Analyse allein beweist keine Ursache.

## Messprotokoll

Die Referenz ist der lokale Stand mit gemeinsamen Teilbaumquotienten. Für die bisherigen 612 Aufgaben werden seine archivierten Einzelergebnisse verwendet. Die Auswertung prüft pro Aufgabe, dass die bisherigen Generierungskosten nach Abzug der Erweiterung exakt übereinstimmen. Für die 48 zusätzlichen Aufgaben werden Referenz, Erweiterung und die Variante ohne iterative Gewichtung neu gerechnet. Externe Werte werden erst nach Auswahl der Formeln eingelesen. Gefordert ist an jedem Prüfpunkt ein endlicher Wert mit absolutem Fehler höchstens 10⁻⁸ + 10⁻⁶ · |y|. Der relative Normfehler ist die euklidische Norm des Fehlervektors geteilt durch die Zielnorm. Ersatzprognosen zählen nicht.

Pro Aufgabe gelten für beide Varianten 20 Millionen Generierungseinheiten, 20 Millionen Knotenbesuche für die Anpassung, höchstens 768 Kandidaten, 63 Knoten und zwölf Parameter pro Formel sowie eine kooperative Suchfrist von 30 Sekunden. Die neue Stufe nutzt höchstens vier Millionen übrig gebliebene Generierungseinheiten und lässt 100.000 frei. Die Intervallprüfung nach der Suche ist auf 100.000 zusätzliche Modellvorhersagen beschränkt und separat ausgewiesen. Modellvorhersagen und Generierungseinheiten sind verschiedene Größen. Der Vergleich hält die Suchobergrenzen konstant. Er misst weder gleiche CPU-Zeit noch gleichen tatsächlichen Arbeitsverbrauch.

Die acht neuen Familien haben je sechs zufällige Parametersätze mit permutierten Spalten, 108 Trainingspunkten und 144 externen Punkten. Die erste relevante Koordinate wechselt von dem Bereich 0,3 bis 1,3 in den Bereich 1,45 bis 2,1. Bei beiden Rauschgruppen wird nur das Training mit Gaußrauschen der Standardabweichung 0,0001 gestört. In der zweiten Gruppe kommt bei jeder 19. Zeile ein Fehler von ±0,04 hinzu. Die Prüfwerte bleiben sauber. Diese gezielten Tests verwenden neue Daten und bekannte Strukturideen. Sie ersetzen keinen verblindeten Wettbewerb.

## Kontrolle der Spaltenreihenfolge

Im ersten vollständigen Lauf löste die erweiterte Suche 24 der 48 neuen Aufgaben. Je drei der sechs Quotienten mit cos(z) und mit √(z + sin(z)) scheiterten. Alle sechs Fehlschläge hatten z in der ersten Eingabespalte. Nach dem Tausch der ersten und dritten Spalte wurden alle sechs gelöst, dafür gingen vier andere Treffer verloren. Der Tausch ist eine Sensitivitätsprüfung derselben Aufgaben.

Die bisherige Schleife verbrauchte ihr Kontingent häufig mit Transformationen der ersten Variablen. Die Korrektur prüft je Nennerterm zuerst die Rohkoordinatenpaare der jeweils anderen Spalten. Bei drei Eingaben ist dies genau ein Paar. Die Obergrenzen bleiben erhalten. Bei mehr als drei Eingaben kann die Reihenfolge weiterhin eine Rolle spielen. Ein Regressionstest prüft alle sechs Permutationen eines dreidimensionalen Beispiels.

Für den korrigierten Lauf wurden alle 374 früheren Aufgaben ab drei Spalten erneut gerechnet. Die 238 Aufgaben mit höchstens zwei Spalten haben kein solches Paar und behalten ihren unveränderten Suchpfad. Die 48 neuen Aufgaben wurden mit und ohne iterative Gewichtung erneut gerechnet. Das Verzeichnis first enthält den Stand vor der Korrektur. Nach der Korrektur lösen beide Spaltenanordnungen jeweils alle zwölf Aufgaben. Die Diagnose beim Spaltentausch steht in permutation-check.tsv. Zusätzlich wurden mit einem neuen Zufallsstart zwölf weitere Aufgaben aus den zwei betroffenen Familien erzeugt. Die Ergebnisse stehen in confirmatory.tsv und werden separat gezählt.

## Reproduktion und Lieferstand

Der lokale Java-25-Maven-Lauf umfasst 184 bestandene Tests, darunter acht neue. Die vollständige CI und eine Wettbewerbseinreichung wurden nicht gestartet. Der Folgepatch setzt den lokalen Stand mit gemeinsamen Teilbaumquotienten voraus. Im Nachweisarchiv enthält komplett.patch alle vier lokalen Schritte für den Quellstand 4e53c8a4225cc3dde4d606b205854eff1347a28b. Beide Patches wurden auf Anwendbarkeit geprüft.

Der erste Entwicklungsversuch wurde nach einem fehlgeschlagenen Frequenztest verworfen. Im korrigierten Lauf brachen zwei Aufgaben ohne verwertbare Generierungsdaten ab. Beide wurden mit reduzierter Parallelität und unveränderten Suchgrenzen erneut gerechnet. Beim erneuten Durchlauf nach der Spaltenkorrektur mussten auch rational-0 und rational-1 wegen unterbrochener oder unvollständiger Läufe bei unveränderten Grenzen wiederholt werden. Die Auswertung zählt jede Aufgabe einmal und weist die Arbeit der abgeschlossenen Läufe aus. Die vier verworfenen Einzelversuche sind in den Summen nicht enthalten. Die Kontrollserie ohne iterative Gewichtung wurde nach einer Unterbrechung beim parallelen Maven-Kompilieren vollständig neu gestartet. Die drei historischen Aufgaben mit verändertem Trefferstatus oder verändertem Ranglistenstatus und die beiden unterbrochenen Aufgaben wurden in beiden Varianten nochmals geprüft. Die neuen Ergebnisse stimmen bis auf die Laufzeit feldweise überein. Bei der Referenz stimmen Ausdruck, Normfehler und beide Arbeitszähler überein.

Im entpackten privaten Archiv die Prüfsummen mit `sha256sum -c SHA256SUMS` kontrollieren. Die Befunde lassen sich mit `python3 motifs.py` und `python3 evaluate.py` nachrechnen. Die Einzelfälle stehen in pairs.tsv und audit-425.tsv. Für den Suchlauf in einer Kopie des Archivs nach Kompilierung der gepatchten Java-25-Module `bash reproduce.sh /pfad/zum/checkout` ausführen. Die archivierten Referenzdaten der bisherigen 612 Aufgaben liegen unter reference. Die Lernregeln sind für alle Varianten identisch.

# Definitionsbereiche und Extremfehler bei ERBench

21. Dezember 2026 · Lokaler Vergleich mit [Regelsuche #1787](https://github.com/carstenartur/Regelsuche/commit/4835d91f35c9b6a3c4e5d92564b48c837277f5dc)

**Die vorsichtige Modellauswahl vermeidet zwei von 39 Extremfällen und behält jede der 398 bisherigen numerisch richtigen Formeln.** Der gesamte Gewinn kommt aus zwei Aufgaben im Zusatzpanel. Im größeren Entwicklungspanel ist kein Rückgang der Extremfälle zu sehen. Für eine Änderung der Standardeinstellung reicht das Ergebnis nicht.

## Ergebnisse der exportierten Formeln

| Öffentliche Stichprobe | Treffer vorher → nachher | Extremfälle vorher → nachher | Nichtendliche Fälle vorher → nachher |
|---|---:|---:|---:|
| 256 Familien mit je 3 Ziehungen | 356 → 356 | 28 → 28 | 10 → 10 |
| 64 andere Familien mit je 2 Ziehungen | 42 → 42 | 11 → 9 | 4 → 2 |
| Davon getrennt ausgewertet, 444 historische Fehlschläge aus dem ersten Panel | 38 → 38 | 27 → 27 | 9 → 9 |

Die 444 Fälle hatten im archivierten Lauf von `translated` keinen Treffer in der Rangliste. Sie zählen nur einmal. Beide Panels waren aus früheren Untersuchungen bekannt. Die Ergebnisse sind explorativ. Ein Treffer erfordert auf jedem externen Prüfpunkt eine endliche Vorhersage mit absolutem Fehler höchstens `1e-8 + 1e-6 * abs(y)`. Der skalierte RMSE teilt den RMSE durch den größten absoluten Abstand der Trainingsziele von ihrem Median, mindestens 1e-12. Extrem bedeutet einen Wert über einer Million oder einen nichtendlichen Fehler.

Bei `syneq_5043` sinkt der skalierte Fehler von unendlich auf 51,77 und bei `syneq_409` auf 0,00002659. Keine der beiden Formeln erreicht dadurch auf allen Punkten die Treffertoleranz. Das 99. Perzentil bleibt in beiden Panels unendlich. Der [historische Vergleich](../dynamic-residual-20261221/README.md) mit der damaligen Einreichung ergab 43 und elf Extremfälle. Von der gesamten Verbesserung gegenüber damals entfallen nur zwei auf diesen Patch. Die privaten Wettbewerbsaufgaben und Silverbox wurden hier nicht erneut ausgewertet.

## Was sich durch die strengere Mathematik ändert

Bei sieben Modellwechseln sinkt der Fehler sechsmal. Bei `oeis_506` steigt er von 92.610,65 auf 92.704,04. Alle 178 und 20 bisherigen symbolischen Treffer behalten ihren Ausdruck. Die erneute symbolische Prüfung der sieben Ersatzformeln ergibt keinen weiteren Treffer. Auch die native Java-Vorhersage behält alle 398 numerischen Treffer.

**Bei zusätzlicher strikter Auswertung der gewählten Formeln bleiben 38 statt 37 Extremfälle.** 647 der 896 Modelle haben einen portablen Baum. Die übrigen verwenden im Vergleich weiterhin ihre native Auswertung. Bei `oeis_2436` enthalten sechs externe Punkte x1 = 0. Die Formel enthält 1/sqrt(x1) im Exponenten. Die native Rechenkette liefert über exp(−∞) einen endlichen Grenzwert. Der reelle Ausdruck ist dort undefiniert. Eine stetige Fortsetzung wäre ein eigenes Modell. Die strengere Diagnose behält alle 398 Treffer und weist diese zusätzliche Definitionslücke aus. Auf den übrigen Fällen beseitigt die bessere Arithmetik allein keine Extremfälle.

## Verfahren und Grenzen

1. `RealFormulaEvaluation.evaluate` prüft den portablen Ausdrucksbaum punktweise. Division durch null, nichtpositive Logarithmusargumente, negative Radikanden und null hoch null liefern keine Zahl. Negative Basen erfordern ganzzahlige Exponenten. Die Darstellung enthält keine exakten rationalen Exponenten mit ungeradem Nenner. Weder Kürzen von x/x an der Nullstelle noch ein Epsilon im Nenner ist zulässig.
2. Strukturell passende Ausdrücke verwenden log1p, expm1, den Betrag für die Wurzel eines Quadrats, die Identität für log(exp(x)) oder die Differenz zweier Exponenten beim Quotienten. Bei Bereichsfehlern wiederholt ein begrenzter Dezimalpfad unterstützte Operationen mit 34 Stellen und größerem Exponentenbereich. So darf das Endergebnis auf null runden. Der Pfad behandelt unter anderem exp bis zu einem absoluten Argument von einer Million und ganzzahlige Potenzen bis Betrag 32. Er garantiert keine exakte reelle Arithmetik. Die Diagnose gilt für die berechneten Operanden. Bei verbleibenden numerischen Grenzen ergibt sich RANGE, bei nicht portablen oder zu großen Bäumen UNSUPPORTED.
3. `DomainSelection.select` startet mit der bisherigen Intervallauswahl. Erfüllt sie auf allen Trainingspunkten die Treffertoleranz, bleibt sie erhalten. Sonst prüfen wir Achsen und Ecken in 12,5, 25 und 50 Prozent Abstand sowie radiale Streckungen um Faktor 1,5 und 2. Ganzzahlige Achsen werden gerundet. Ein optionales Prädikat beschränkt die Proben auf zulässige Eingaben. Im Versuch waren keine zusätzlichen Einschränkungen vorgegeben.
4. Eine nichtendliche Probe oder mehr als das Millionenfache des maximalen absoluten Trainingsziels ist ein Warnsignal. Höchstens 32 Modelle einschließlich Ausgangsmodell werden geprüft. Die Wurzel des größeren inneren oder äußeren Validierungs-NMSE darf höchstens das 1,25-Fache des ursprünglichen Wertes erreichen, mit Untergrenze 1e-10 für die Schwelle. Wir wechseln nur zu einer vollständigen Formel der Rangliste. Es gibt keine Ersatzwerte für einzelne Prüfpunkte. Künstliche Proben beweisen keine Definitionsverletzung auf dem tatsächlichen Einsatzgebiet.

## Budget und Kontrolle

Pro Aufgabe wird die Rangliste einmal erzeugt und beiden Auswahlverfahren übergeben. Erst danach liest der Treiber die externen Daten. Beide Verfahren haben dieselben Obergrenzen von 768 Kandidaten, je 20 Millionen Arbeitseinheiten für Erzeugung und Anpassung, 30 Sekunden Suchfrist und 100.000 Vorhersageprüfungen einschließlich der Intervallauswahl. Acht Prozesse mit jeweils einem aktiven Prozessor und 420 MiB Java-Heap arbeiten parallel. Das Zählbudget erfasst Modellaufrufe, keine einzelnen Rechenoperationen im Dezimalpfad.

Alle 896 Suchen endeten regulär. Die tatsächlich verbrauchten Auswahlprüfungen steigen von 74.985 auf 401.536, maximal 3.967 pro Aufgabe. Die summierte Auswahlzeit steigt von 1,37 auf 2,38 Sekunden neben 1.224 Sekunden gemeinsamer Suche. Das entspricht rund 0,08 Prozent zusätzlicher Zeit bezogen auf Suche und Auswahl. Es handelt sich um summierte Einzelmessungen in fester Reihenfolge, keine kontrollierte Laufzeitstudie. Die zusätzliche diagnostische Auswertung der externen Prüfpunkte gehört zur Bewertung. Nach der Messung wurden die optionale Eingabebeschränkung und Schutzgrenzen für sehr breite Daten und große Bäume ergänzt. Im Versuch gab es keine solche Beschränkung.

Die großzügigere Vorstudie erlaubte bis zum Vierfachen des Validierungsfehlers mit Untergrenze 0,05 und weiter entfernte Achsenproben. Sie senkte die Zahl der Extremfälle auf 34, verlor aber einen bisherigen Treffer. Eine Zwischenversion behandelte jeden Unterlauf als ungültige Vorhersage und verlor so im separaten Auswertungstest sechs Treffer. Beide Varianten wurden verworfen.

## Reproduktion

Im Checkout mit diesem Patch unter Linux mit Java 25, Maven und den [Python-Abhängigkeiten](../dynamic-residual-20261221/replay/requirements.txt) den Befehl `bash docs/research/domain-selection-20261221/reproduce.sh` ausführen. Das Skript meldet das Arbeitsverzeichnis. Die Eingaben stammen aus dem fixierten öffentlichen ERBench-Korpus. Der Nachweis der symbolischen Übereinstimmung verwendet die permutierten Referenzen des Autors. Im lokalen Lauf wurden bereits vorliegende Export- und Symbolwerte nur bei identischem Ausdruck und gleicher Aufgabenkennung wiederverwendet. Das Skript berechnet sie im frischen Arbeitsverzeichnis erneut.

Die Spalten von `partNN.tsv` enthalten Kennung, Abbruchstatus, Erzeugungs- und Anpassungsaufwand, Prüfzahlen vorher und nachher, inspizierte Modelle, Warnung, Wechsel, Suchzeit und beide Auswahlzeiten in ns. Danach folgen je Modell Anzahl ungültiger Werte, Toleranzverletzungen, skalierter RMSE, Familie und Ausdruck. Den Schluss bilden Portabilität, Anzahl DOMAIN, RANGE, abweichende Werte, Toleranzverletzungen und RMSE im separaten Auswertungstest. `export.tsv` enthält je Kennung zweimal Java-Treffer, Exporttreffer, Exportfehler und Status. `symbolic.tsv` enthält Kennung, symbolische Treffer vorher und nachher sowie Zugehörigkeit zu den historischen 444.

Implementierung und Auswertung mit OpenAI Codex.

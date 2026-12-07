# Direkter Vergleich mit Diofantos auf anonymen TM-OEIS-Präfixen

Bei fünf Sekunden je Folge fanden Regelsuche und das unveränderte Diofantos jeweils neun richtige Zehnerprognosen unter 48 Aufgaben. Acht Treffer waren gemeinsam. Regelsuche entschied bei den anderen 39 Aufgaben selbst, sich zu enthalten. Bei Diofantos endete auf 39 Aufgaben die laufende Suche am Zeitlimit. Alle 48 SDK-Prognosen des Differenzenprofils stimmen mit seinem früheren vollständigen TM-OEIS-Lauf überein.

## Eingaben und Scoring

Die 48 A-Nummern wurden vor der Ausführung per festem Hash aus allen 10.000 Einträgen ausgewählt. Jeder Solver erhielt dieselben 25 Zahlen mit Indexursprung null. Nur zehn als ganze Zahlen vollständig richtige Folgenglieder zählen als Treffer. Das ist bei einzelnen hohen Werten strenger als die relative Toleranz 10⁻¹⁰ in der publizierten Diofantos-Auswertung. Die tatsächlichen Katalog-Offsets wurden erst in der nachträglichen Prüfung der mathematischen Definitionen berücksichtigt. Die Literaturwerte von Diofantos und MoadeeB verwenden andere Rechenbedingungen. Das kleine direkte Panel schätzt die Ergebnisse bei den hier gesetzten Betriebsbudgets. [Vorabprotokoll](protocol.md) · [Originalauswertung der Autoren](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/exact_ed.py#L875)

## Fünf Sekunden je Aufgabe

| Arm | Richtig | Falsch | Enthaltung | Zeitlimit | Ausführungsfehler | Median je Anfrage | Summe Anfragen | Summe Start und Aufwärmen |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Regelsuche mit Differenzenprodukten | 9 | 0 | 39 | 0 | 0 | 4,47 ms | 0,397 s | 0,282 s |
| Zusätzlich dünn besetzte implizite Rekurrenzen | 9 | 0 | 39 | 0 | 0 | 7,08 ms | 0,880 s | 0,328 s |
| Diofantos | 9 | 0 | 0 | 39 | 0 | 5,004 s | 200,814 s | 29,959 s |

Der Median umfasst auch abgebrochene Anfragen. Die eingetragene Zeit enthält das Aufwecken der Zeitüberwachung und kann deshalb einige Millisekunden über der Grenze liegen. Suche, Rekonstruktion der zehn Glieder und Rückgabe liefen auf demselben logischen Kern. Beide JVMs starteten einmal. Für Diofantos wurden nach Abbrüchen neue Prozesse gestartet, insgesamt 39 einschließlich des ersten. Jeder Start schließt die Initialisierung und die gleiche Fibonacci-Aufwärmanfrage ein. Die [Einzeldaten](five-seconds.tsv) enthalten alle Prognosen, Referenzwerte, Zeiten und Anlaufkosten.

## Dreißig Sekunden bei den ersten acht Hashpositionen

| Arm | Ergebnisse bei 5 s auf genau diesen acht Fällen | Ergebnisse bei 30 s | Median je Anfrage bei 30 s | Summe Anfragen | Summe Start und Aufwärmen |
|---|---|---|---:|---:|---:|
| Regelsuche mit Differenzenprodukten | 1 richtig, 7 Enthaltungen | 1 richtig, 7 Enthaltungen | 10,20 ms | 0,202 s | 0,177 s |
| Zusätzlich dünn besetzte implizite Rekurrenzen | 1 richtig, 7 Enthaltungen | 1 richtig, 7 Enthaltungen | 8,01 ms | 0,164 s | 0,363 s |
| Diofantos | 1 richtig, 7 Zeitlimits | 1 richtig, 1 falsch, 6 Zeitlimits | 30,030 s | 187,652 s | 4,505 s |

Der einzige Wechsel betrifft A007875 bei Diofantos. Hier führte die längere Suche zu einer falschen Zehnerprognose. Alle drei Verfahren behielten ihren einen richtigen Treffer. Sechs von acht Diofantos-Anfragen waren bei 30 Sekunden weiterhin offen. Über die Qualität bei noch längerem Budget gibt dieser Versuch keine Auskunft. Sämtliche Prozesse endeten ohne Ausführungsfehler. [Einzelentscheidungen und Laufzeiten](thirty-seconds.tsv)

## Was die beiden exklusiven Treffer erklären

**A001704** ist die Dezimalverkettung von n und n+1 mit Katalogbeginn bei 1. Das SDK sagte die zehn zurückgehaltenen Werte richtig voraus. Seine Fortsetzung blieb bei einer nachträglich geprüften 128-Schritt-Prognose bis einschließlich n=98 richtig. Bei n=99 entsteht 10.000, während die Verkettung von 99 und 100 den Wert 99.100 ergibt. Bei fünf Sekunden hatte Diofantos hier das Zeitlimit erreicht. [OEIS-Definition](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/seq/A001/A001704.seq)

**A055649** schreibt jede Ziffer einer Zahl zur Basis 11 als zweistellige Dezimalgruppe. Diofantos fand eine lineare Rekurrenz der Ordnung zehn, die alle 56 vorliegenden TM-Werte reproduzierte. Die Summe von elf aufeinanderfolgenden Werten wächst nach dieser Hypothese je Schritt um 100. Daraus folgt, dass ein Wert nach elf Schritten um 100 steigt. Bei 121 = 11² berechnete die gefundene Regel daher 1.100. Die Zifferngruppen der Definition ergeben 10.000. Regelsuche enthielt sich hier. Diese beiden Fälle motivieren Prüfindizes an der nächsten Änderung der Stellenzahl und konkurrierende Hypothesen für Zifferngruppen. [OEIS-Definition](https://github.com/oeis/oeisdata/blob/bad7b4f6390ba97a8a74ae5622c6dd7da5606216/seq/A055/A055649.seq) · [Beide Gegenbeispiele](digits.tsv)

[Kommandos, Softwarestände, geprüfte Quellen und Datenhashes](reproduce.md)

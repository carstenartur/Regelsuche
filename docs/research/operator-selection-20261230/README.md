# Operatorauswahl in der allgemeinen Formelsuche

## Fehleranalyse der harten Auswahl

Die erste Implementierung sperrte mit `POWER` vollständige Suchverfahren für Potenzprodukte, verschobene Potenzen und elementare Faktoren. Damit gingen auch Vorschläge verloren, die beispielsweise nur Multiplikation und Division benötigen. Außerdem können die nativen Prädiktoren mit Fallunterscheidungen die Prüfung eines reinen Formelbaums nicht allein durch ihren Anzeigetext bestehen.

Bei den sechs verlorenen öffentlichen Aufgaben war die Suche jeweils regulär beendet. Für alle sechs ließen sich aus den erfolgreichen Kontrollformeln Darstellungen mit den neun erlaubten Operationen angeben. Diese bestanden auf den geprüften Daten die externe numerische Kontrolle und mindestens einmal die unveränderte symbolische Prüfung `metrics.recovery`. Das zeigt die Darstellbarkeit. Es ist kein Suchergebnis und kein Beweis der Gleichheit auf einem größeren Definitionsbereich.

Der korrigierte Kern erzeugt bei eingeschränkter Sprache eigenständige ausführbare Bäume aus den typisierten Faktoren. Ganzzahlige Potenzen können als Produkte und negative Exponenten mit Division dargestellt werden. Für positive Basen kann etwa `exp(log(x)/2)` eine Wurzel ausdrücken. Für geometrische Folgen wird die positive Basis logarithmiert. Die neuen Kandidaten durchlaufen die übliche Validierung. Die Suche liest dafür weder Referenzformeln noch externe Testwerte. Vorhandene native Schutzbedingungen werden nicht durch Textumschreibungen entfernt.

Bei der isolierten Prüfung der geometrischen Folge und eines separaten internen Wurzelprodukts fand die Suche jeweils in drei Durchläufen die erwartete Darstellung. Für die geometrische Folge schwankte die symbolische Bewertung derselben Ausgabe. Diese Einzelprüfungen ersetzen den gepaarten Vergleich der korrigierten Suche auf allen Aufgaben nicht. Die unten aufgeführten Stichprobenwerte der harten Auswahl gelten für die erste Implementierung.

### Vergleich mit dem Stand vom 22. Dezember

Für die [historische Revision](https://github.com/carstenartur/Regelsuche/commit/455386c9da0db84268e89383b0c830bec52d0c3d) liegen auf dem öffentlichen Vergleichssatz 30 symbolische und 141 numerische Treffer bei 512 Aufgaben vor. Die historischen Grenzen waren 30 Sekunden Wandzeit pro Suche, 768 Kandidaten und je 20 Millionen Auswertungen für Erzeugung und Anpassung. Das Archiv enthält keine individuellen CPU-Zeiten. Das Zeitlimit der unten dokumentierten 10.000er-Reihe weicht davon ab.

Am 31. Dezember lieferte die [korrigierte Suche](https://github.com/carstenartur/Regelsuche/commit/7d3676fd6e82b540d587b2329007ffda6cb4f924) ohne Operatorvorgabe für alle 512 Aufgaben exakt denselben Formeltext wie das Archiv. Die Präferenz für die neun Operatoren behielt alle symbolischen und numerischen Treffer und gewann einen numerischen Treffer hinzu. Bei der harten Auswahl gingen sieben bisherige symbolische und 65 numerische Treffer verloren. Sie ist sinnvoll, wenn eine Anwendung die Formelsprache zwingend begrenzen muss.

| Auswahl | Geänderte Antworten | Symbolische Treffer | Gewinne / Verluste | Numerische Treffer | Gewinne / Verluste |
|---|---:|---:|---:|---:|---:|
| Ohne Vorgabe | 0 | 30 | 0 / 0 | 141 | 0 / 0 |
| Neun Operatoren bevorzugt | 11 | 30 | 0 / 0 | 142 | 1 / 0 |
| Nur diese neun erlaubt | 364 | 31 | 8 / 7 | 81 | 5 / 65 |

Für alle drei Varianten galten die Grenzen vom 22. Dezember. Die Auswahl der Operatoren erfolgte über `FormulaLanguage` im bisherigen Suchlauf mit den ursprünglichen Prioren. Bevorzugt oder allein erlaubt waren Addition, Subtraktion, Multiplikation, Division, Sinus, Kosinus, Tangens, Logarithmus und Exponentialfunktion. Die Messung bezieht sich auf den historischen Treiber und die öffentliche Stichprobe. Die [optionalen Graphverfahren](../scalar-index/chain-20261231.md) waren ausgeschaltet.

| Auswahl | CPU-Sekunden | Summierte Wandzeit in Sekunden | Auswertungen zur Erzeugung | Auswertungen zur Anpassung |
|---|---:|---:|---:|---:|
| Ohne Vorgabe | 69,971 | 81,270 | 5.477.927.118 | 236.324.552 |
| Bevorzugt | 78,652 | 96,978 | 5.477.024.543 | 233.941.883 |
| Hart begrenzt | 65,615 | 76,071 | 5.485.515.447 | 124.977.857 |

Zeit und Arbeit sind über die Aufgaben summiert. Die CPU-Zeit misst den Java-Suchthread einschließlich der Modellauswahl. In jedem Lauf endeten 511 Suchen regulär, keine überschritt die Frist. Die neundimensionale Aufgabe behielt wie im Archiv die Medianantwort. Insgesamt nutzte jede Variante zweimal den Median.

**Auswertung.** Nach dem Festschreiben der Antworten bewertete der unveränderte Originalauswerter 367 unterschiedliche geänderte Paare aus Aufgabe und Formel. Nach einem Prozessabbruch blieben die ersten 194 vollständigen Urteile erhalten. Die restlichen 173 wurden mit drei statt acht Prozessen ausgewertet. Für alle Paare liegt ein Urteil vor. Zwei weitere Prüfungen von je 35 maßgeblichen Antworten bestätigten alle 70 symbolischen und numerischen Urteile.

Bei 249 Aufgaben ohne Vorgabe, 249 mit Präferenz und 139 mit harter Grenze erreichte mindestens ein Teilprozess des Auswerters sein Zeitlimit. Lässt man jedes Paar mit einer solchen Überschreitung auf einer der beiden Seiten weg, stehen bei der harten Grenze sechs symbolische Gewinne sieben Verlusten gegenüber. Der zusätzliche numerische Treffer der Präferenz entfällt in dieser Teilmenge. Keine der beiden Einstellungen erfüllt das vorab festgelegte Kriterium für einen verlustfreien symbolischen Gewinn.

**Kontrolle des Exports.** Der alte Treiber verwendet die Modellanzeige. Diese schrieb bei 115 Antworten der harten Auswahl Produkte als Potenzen. Der SDK-Bericht verwendet vorrangig den ausführbaren Formelbaum. Bei identischen Kandidatenlisten, Trainingsvorhersagen und Arbeitszählern hielten alle 3.842 geprüften Kandidaten und 512 Endausgaben des Baumexports die Sprachgrenze ein. 128 Endausgaben hatten einen anderen Text als beim historischen Export. Alle 512 symbolischen und numerischen Urteile blieben gleich. Für den Hauptvergleich gilt durchgehend der historische Export.

#### Vorab festgelegte Bedingungen

1. Dieselben 512 Trainingsmatrizen, Prioren und Einstellungen für alle Varianten verwenden. Die historisch nicht unterstützte neundimensionale Aufgabe mit ihrer Medianantwort im Nenner belassen. Keine nachträgliche Auswahl günstiger Aufgaben.
2. Neben den archivierten Antworten des damaligen Profils die heutige Suche einmal unverändert, einmal mit `preferredOperators` und einmal mit `allowedOperators` ausführen. Für jeden Lauf dieselben Limits und die ursprüngliche Auswahl und Exportprüfung anwenden. Keine Vereinigung von Antworten aus mehreren Läufen. Wandzeit, CPU-Verbrauch, Arbeit und Abbrüche getrennt protokollieren.
3. Erst nach Festschreiben der Ausgaben die permutierten Referenzen und externen Messwerte für die Bewertung öffnen. Für gleiche Ausgaben je Aufgabe dasselbe Urteil verwenden. Änderungen mit `metrics.recovery` aus dem [ERBench-Paket](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/tree/95bf15c27de68c3f170ca6140d2e4a811c60344f) prüfen. Gewinne, Verluste und technische Ausfälle getrennt erfassen.
4. Eine Verbesserung ohne Verlust verlangt mindestens einen neuen und keinen verlorenen symbolischen Treffer. Ein positiver Saldo allein genügt nicht. Auf den verdeckten Wettbewerbsaufgaben ist dieses Kriterium anhand eines Gesamtwerts allein nicht prüfbar.

## Vorversuch mit dem allgemeinen Suchprofil vom 30. Dezember 2026

Zwei ERBench-Aufgaben wurden mit der vorsichtigen Präferenz in allen drei Durchgängen zusätzlich symbolisch erkannt. Die Bedingung, bei identischem Budget keinen bisherigen Treffer zu verlieren, wurde über die drei vollständigen Durchgänge nicht erfüllt. Die Präferenz bleibt deshalb optional. Der Standardaufruf und die historische Einreichung bleiben unverändert.

### Paarvergleich mit bevorzugten Operatoren

| Aufgaben | Runde | Paare | Geänderte Antworten | Symbolisch gewonnen | Symbolisch verloren | Netto | Numerisch gewonnen / verloren |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| ERBench | 1 | 10.000 | 111 | 3 | 0 | +3 | 5 / 0 |
| ERBench | 2 | 10.000 | 113 | 2 | 1 | +1 | 6 / 0 |
| ERBench | 3 | 10.000 | 136 | 3 | 2 | +1 | 5 / 2 |
| Interne Blindaufgaben | 1 | 1.152 | 2 | 0 | 0 | +0 | 0 / 0 |
| Interne Blindaufgaben | 2 | 1.152 | 2 | 0 | 0 | +0 | 0 / 0 |
| Interne Blindaufgaben | 3 | 1.152 | 7 | 1 | 0 | +1 | 1 / 0 |

In allen drei Runden fanden sich für `eponymous_140` die Summe `x1+x2` und für `feynman_40` der Quotient `x2/x1`. Das sind zwei verschiedene Aufgaben. Die Wiederholungen messen Stabilität. Die drei Runden sind keine unabhängigen Datensätze.

Beide Varianten nutzten `ScientificSearch.discover` mit `SYMBOLIC_REGRESSION`, derselben Matrix, derselben internen Aufteilung und denselben CPU-Grenzen. Der Vergleichsarm setzte zusätzlich `preferredOperators(ADD, SUBTRACT, MULTIPLY, DIVIDE, SIN, COS, TAN, LOG, EXP)`. Pro Aufruf galten 150 ms kooperative CPU-Zeit und eine Annahmegrenze von 200 ms einschließlich Ergebnisauswahl. Verspätete Antworten zählten als Fehlschläge. Die Reihenfolge wechselte je Aufgabe und Runde. Der Verbrauch für die jeweils 33.456 Aufrufe einschließlich Blindaufgaben betrug 612,18 CPU-Sekunden in der Kontrolle und 617,72 mit Präferenz. 24 beziehungsweise 27 Antworten waren verspätet.

Die lokale Auswertung verwendete die unveränderte ERBench-Funktion `metrics.recovery`. Identische Antworten derselben Aufgabe sind Gleichstände. Ausgewertet wurden alle Unterschiede, insgesamt 277 verschiedene Paare aus Aufgabe und rechtzeitiger Formel. Eine serielle Zweitprüfung bestätigte die 13 unterschiedlichen fristgerechten Antworten mit verändertem symbolischem Urteil. Die separate numerische Prüfung verlangt für alle externen Punkte endliche, reelle Werte mit einem absoluten Fehler von höchstens `1e-8 + 1e-6 * abs(y)`. Die Tabelle berichtet Veränderungen gegenüber der Kontrolle. Aus diesen Differenzen lässt sich keine absolute Ranglistenpunktzahl errechnen.

### Zeitbegrenzung

Bei den ERBench-Paaren mit zwei vollständig abgeschlossenen und rechtzeitigen Suchen ergaben sich je Runde +2 / −0, +2 / −0, +2 / −0. Diese Teilmenge lässt die zeitlich begrenzten Fälle aus. Für die Hauptwertung zählen sie mit.

Für alle 358 Paare, bei denen mindestens ein Lauf intern das Zeitlimit erreichte oder verspätet antwortete, wurden beide Varianten nochmals mit je 900 ms kooperativer CPU-Zeit und einer Annahmegrenze von einer Sekunde ausgeführt. Diese Zusatzprüfung ergab auf den darin enthaltenen ERBench-Fällen 0 Gewinne und 0 Verluste, auf den internen Blindfällen 0 Gewinne und 0 Verluste. Die Nachprüfung ersetzt keinen Wert der Haupttabelle. Sie erlaubt keine Aussage darüber, wie alle 10.000 Aufgaben mit einer Sekunde ausfallen würden.

Die drei Verluste betrafen `strogatz_4`, `syneq_4820` und `srds_172`. Im letzten Fall lag dieselbe Formel erst nach der Annahmegrenze vor. Beim längeren Nachtest lieferten beide Varianten in allen drei Fällen exakt die zuvor erfolgreiche Kontrollformel. Auch die zeitabhängigen Gewinne verschwanden. Die beiden stabilen Fälle gehörten in keiner Runde zu dieser Nachprüfung.

### Entwicklungsschritte und Grenzen

1. Vor der Korrektur erzielte eine harte Beschränkung auf neun Operationen bei 192 vorab ausgewählten ERBench-Aufgaben pro Runde 23 statt 28 symbolische Treffer. Eine Aufgabe kam hinzu, sechs gingen verloren. Auf 36 internen Blindaufgaben erzielte sie einen statt zwei Treffer. Die Stichprobe wurde auch zur Verbesserung der harten Variante verwendet. Die Resultate beschreiben diese Stichprobe.
2. In einem ersten vollständigen Versuch mit zusätzlicher Anpassung von Faktor und Offset verloren zehn geometrische Folgen mit nur zwei oder drei verschiedenen Werten ihren Treffer. Die vollständige Kontrollmessung der angepassten Variante ergab +1 / −11, +3 / −11, +1 / −11 auf ERBench.
3. Die letzte Variante prüft bevorzugte Grundterme ohne zusätzliche Parameter. Ein Term muss auf den Anpassungsdaten weniger quadratischen Fehler verursachen als deren Mittelwert. Das Auswahlkriterium greift vor der gewöhnlichen Validierung. Die harte Sprachauswahl kann weiterhin erlaubte Faktoren und Verschiebungen anpassen.

Die Änderung entstand aus der Fehleranalyse auf demselben Bestand. Das Ergebnis ist explorativ. Ein belastbarer Nachweis der Übertragbarkeit erfordert andere Daten. Der [ERBench-Leitfaden](https://equation-discovery.ti2.fmi.uni-jena.de/submission/submission.html) nennt die neun Funktionen für die Konstruktion der Ziele. Eine harte Begrenzung der Schreibweise kann auch äquivalente Darstellungen ausschließen. Der hier verwendete allgemeine Suchpfad unterscheidet sich vom historischen Einreichungstreiber. Eine Einreichung wurde nicht vorgenommen.

[API und Beispiele](../../search-clients.md) · [Formellabor](../../../browser/formellabor/README.md)

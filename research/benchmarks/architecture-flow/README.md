# Wo gehen Lösungen verloren?

Bei 41 Vollanpassungen blieben alle Siegerformeln und alle 74.988 Vorhersagen unverändert. Die Ablaufverfolgung hat eine fehlerhafte Übergabe aufgedeckt. Im ersten Versuch blieben beim Ende des CPU-Budgets für `gas` 73 bereits bewertete Einträge im symbolischen Teilarchiv. Ihre beste RMSE von 9,497 lag über den 5,890 des Siegers. Die Korrektur übernimmt die vorhandenen Bewertungen auf identischen Zeilen und in identischen Einheiten auch nach Ablauf der Suchfrist. Die Einträge müssen dafür keine weiteren Vorhersagen berechnen.

**Der Aufwand zum Verstehen einzelner Methoden dürfte gesunken sein. Das Gesamtpaket ist gewachsen.** Es gibt keinen gemessenen Genauigkeitsgewinn. Die Tests prüfen die Korrektheit der Auswahl und die Nachvollziehbarkeit von Übergängen. Sie messen keine menschliche Bearbeitungszeit.

## Welche acht Änderungen greifen?

| Maßnahme | Ausführung und Grenze |
|---|---|
| 1. Suchwege erfassen | Die [Bestandsaufnahme](inventory.md) trennt Erzeugung, Eignung als Elternformel, Zulassung und endgültige Wahl. Sie nennt auch Wege außerhalb des Versuchs. |
| 2. Ergebnisformeln einheitlich darstellen | `FormulaLeaders.Entry` führt Formel, Herkunft, bekannte RMSE, Validierungsfehler, Randempfindlichkeit und bisheriges Minimum zusammen. Vorschläge vor dem Fit und nicht exportierbare Modelle haben einen anderen Status. |
| 3. Fehler vergleichbar berechnen | `FormulaError` summiert Fehlerquadrate und Zeilenzahlen. Die beschreibende Auswahl minimiert die RMSE auf allen Beobachtungen, bei exaktem Gleichstand die Operationenzahl, danach gilt Eingangsreihenfolge. Die Prognose hat einen separaten Vertrag. |
| 4. Vollständig bewertete Lösungen erhalten | `FormulaLeaders.Book` trennt das Ergebnisarchiv von Rang- und Elternlisten. Die Übernahme beider Teilarchive im Vollmodus prüft das Messprogramm nach Stufe, ID, RMSE und Häufigkeit. |
| 5. Schritte trennen | In der Gleichungssuche sind Erzeugen, Validieren, Erweitern und Abschluss getrennt. Im Vollmodus sind vier Operationen einzeln ausführbar und umstellbar. Gemeinsam genutzte Neuanpassungen prüfen den Bereich vor der Weitergabe. |
| 6. Ablauf deklarieren | `SearchFlow` liest eine kurze, typisierte Sprache mit CPU-Grenzen. Sie führt die vier bestehenden Suchwege aus. Die bislang für den Vollversuch nötigen temporären Quelltextänderungen entfallen. Bisherige Prognoseaufrufe wechseln nicht automatisch in diesen Modus. |
| 7. Entscheidungen debuggen | `SearchTrace` erfasst im aufrufenden Thread IDs, Eltern, Gründe und Messwerte. Über `watch`, `history`, `breakAt` und `replay` lassen sich Entscheidungen beobachten und Formeln erneut auswerten. `only` isoliert eine Stufe. |
| 8. Doppelte Implementierungen abbauen | 15 Anbieter teilen vier Einstiegsmethoden. Drei exakte Suchen teilen Bereichs- und Wiederholungsprüfung, fünf Modellfamilien ihre direkte Auswertung. Der Parser trennt Grammatik und Vorzeichenprüfung. |

## Einstieg für die Fehlersuche

```java
var plan = SearchFlow.parse("""
        fit all 37000
        adaptive 12500
        structure 5500
        learned 7000
        symbolic 10000
        """);
var trace = new SearchTrace();
int id = trace.watch(ScientificFormula.input(0).sin());
trace.breakAt(e -> e.id() == id && e.reason().equals("DOMAIN"),
        prefix -> System.out.println(prefix.getLast()));
var leaders = trace.run(() -> plan.fit(x, y));
var answer = leaders.bestKnown().orElseThrow();
var path = trace.history(id);
double firstValue = trace.replay(id, x[0]);
```

Die Beobachtung einer Formel speist sie nicht in die Suche ein. Die ID gilt innerhalb der Sitzung. Portable Bäume enthalten die konkreten Konstanten. Opake Auswerter verwenden Objektidentität. Eine leere Historie sagt nur, dass die Formel an den erfassten Stellen nicht aufgetreten ist. Der letzte Schritt vor einem Abbruch kann eine ganze Restliste betreffen. Beim Nachspielen einer Stufe mit `plan.only(SearchFlow.Operation.LEARNED)` werden die Formeln neu gesucht. Ein Aufruf von `trace.replay` wertet dagegen einen schon vorhandenen Ausdruck aus. Zeitlimits können bei neuer Ausführung an einer anderen Stelle greifen.

## Vergleich der 41 Messreihen

Ausgangsstand ist [der Quellbaum von #1861](https://github.com/carstenartur/Regelsuche/commit/52ed095fdffba08ec3ef3031e8200c528177847d), identisch mit der lokalen Grundlage des letzten Vollversuchs. Der Referenzlauf nutzt dessen zwei isolierte Anpassungen für die vollständigen Messreihen. Der neue Lauf nutzt die produktive API. Die historische Auswertung legte alle bekannten Antworten von Anfang an offen. Die gemessene Genauigkeit gilt deshalb nur für diese Beobachtungen.

Pro Reihe und Variante liefen eine frische JVM unter JDK 25 mit einem zugewiesenen Kern, Serial GC und 710 MiB maximalem Heap. Drei unabhängige Reihen konnten gleichzeitig laufen. Für die Suche standen jeweils 37 Prozess-CPU-Sekunden bereit. Die Stufen erhielten 12,5 / 5,5 / 7 / 10 Sekunden innerhalb dieser Grenze. Der feste Startwert der gelernten Suche war 20270101. Laufende Fits und der Abschluss beachten die Frist kooperativ. Die Gesamtkontrolle über 45 CPU-Sekunden umfasst Start, Suche und Export, gemessen mit wait4. Sie prüft nachträglich, kein Prozess wurde wegen der Zeit beendet. Das alte Programm schreibt Kandidaten während der Suche. Der neue Lauf enthält die Aufzeichnung im Suchbudget und exportiert das Protokoll danach. Deshalb und wegen der Zeitstreuung belegt ein einzelnes Paar je Reihe keinen Geschwindigkeitsvorteil.

| Kennzahl | Ausgang | Umbau mit Protokoll |
|---|---:|---:|
| CPU-Sekunden gesamt | 372,31 | 354,91 |
| Median je Reihe | 6,03 | 5,58 |
| Maximum je Reihe | 44,12 | 44,75 |
| Über 45 Sekunden | 0 | 0 |
| Archiveinträge | 27.422 | 28.028 |
| Operationen der Sieger im Median | 137 | 137 |
| Besser / gleich / schlechter als die gespeicherte explizite Referenz | 5 / 2 / 34 | 5 / 2 / 34 |

Die letzte Zeile verwendet die bereits vorliegenden besten expliziten Referenzformeln je Reihe (Polynom oder dünn besetztes Modell). Die Toleranz beträgt 10⁻⁸ mal die Zielstandardabweichung. Diese Referenzen wurden hier nicht erneut trainiert. Der Neuvergleich mit gleichem Budget betrifft die zwei Regelsuche-Stände. Weder der alte noch der neue Sieger wurde nach Kenntnis der Referenzen ausgewählt.

## Verlustbilanz

1. **Endauswahl.** 156.981 Ereignisse bilden den protokollierten Lauf ab. Für 28.028 Aufnahmen gibt es je genau eine Abschlussentscheidung. 27.987 Einträge hatten höhere RMSE und 41 gewannen. Es gab keinen Gleichstand an der Spitze. Die unabhängige Auswertung prüft auch Mehrfacheinträge und berechnet die Siegerfehler aus den Vorhersagen erneut.
2. **Übergaben.** Im [Pilotlauf](pilot.json) fehlten 73 von 3.603 symbolischen Übergaben. Nach der Korrektur stimmen 3.611 von 3.611 symbolischen und 7.258 von 7.258 gelernten Einträgen überein. Alle 73 zuvor liegengelassenen Vorkommen erscheinen im korrigierten Lauf wieder. Ein Ausdruck war bereits über eine andere Stufe vorhanden.
3. **Zwischen den Läufen.** 27.398 ursprüngliche Einträge tauchten mit identischer Stufe, Formel, Größe und RMSE wieder auf. 630 kamen hinzu. Für 24 frühere Ausdrücke fehlte jede direkte Spur, im Export als `missing_unaccounted` geführt. Alle 24 waren schlechter als der Sieger ihrer Reihe.
4. **Gegenprobe.** In den vier betroffenen Stufen meldet der Zeitlauf jeweils ein Budgetende. Wir haben jede Stufe zweimal isoliert gestartet und den Haltepunkt nach der beobachteten Anzahl erfolgreicher Vorschläge gesetzt. Als Vorgabe dienten die Anzahl, die Daten und die Operation. Beide so berechneten Listen waren einschließlich Reihenfolge, Ausdruck, Größe und Fehler identisch mit dem entsprechenden Ausschnitt des alten bzw. neuen Laufs. [Alle 24 Unterschiede](replay.txt) ließen sich durch die Abbruchposition reproduzieren. Diese zusätzlichen Diagnoseläufe beeinflussen weder die Gewinner noch die Laufzeitmessung.

| Reihe | Stufe | Früher | Jetzt | Fehlende Ausdrücke |
|---|---|---:|---:|---:|
| traffic | adaptiv | 11 | 8 | 3 |
| gas | adaptiv | 12 | 10 | 2 |
| traffic | gelernt | 135 | 118 | 17 |
| concrete | gelernt | 285 | 283 | 2 |

Die Gegenprobe erklärt die beobachteten Differenzen auf Stufenebene. Sie beweist weder einen individuellen Ablehnungsgrund im ursprünglichen Lauf noch die Erfassung sämtlicher interner Optimierungsschritte. Nicht erzeugte Ausdrücke, Darstellungen ohne exportierbare Formel und nie besuchte Zweige entziehen sich einem vollständigen Einzelnachweis.

## Ist der Code einfacher?

| Gesamtes wissenschaftliches Java-Paket | main vor der Serie | Grundlage #1861 | Umbau |
|---|---:|---:|---:|
| Produktionsdateien | 316 | 321 | 325 |
| Codezeilen ohne Kommentare und Leerzeilen | 49.725 | 50.313 | 50.467 |
| Methoden | 4.146 | 4.199 | 4.184 |
| Verzweigungen nach AST | 17.777 | 17.917 | 17.926 |
| Summe der Methodenkomplexitäten | 21.911 | 22.104 | 22.098 |
| Größte Methodenkomplexität | 60 | 60 | 41 |
| Methoden über 15 | 283 | 283 | 281 |
| Zeilen in wiederholten Sechserfolgen | 403 | 403 | 271 |

Der Spitzenwert im bisherigen Parser fiel von 60 auf 14. Paketweit liegt die Spitze jetzt bei `LinkageSearch.discrete`. Gegenüber #1861 sank die Zahl exakt wiederholter Zeilen um 32,8 %. Die Summe der Methodenkomplexitäten sank nur um 6, die Zahl der Verzweigungen stieg um 9. Gegenüber main einschließlich der vier Vorarbeiten steigen beide Summen. Die Methode zur Zählung und ihre Grenzen stehen im [Messprotokoll](inventory.md). Rohwerte enthalten [der Vergleich mit #1861](complexity.json) und [der Vergleich mit main](against-main.json).

## Wiederholung

[Einzelwerte](summary.csv) und [Gesamtergebnis](summary.json) sind aus den ungerundeten Messwerten erzeugt. Die gesonderten Nachweisdaten enthalten `full/` mit den 41 Eingabedateien, Referenzen, die Messordner `before/`, `after/`, `pilot/` und die isolierten Gegenproben unter `replay/`. `run.sh` prüft die Eingaben per SHA-256. Die Skripte benötigen Linux, Python ab 3.9 und JDK 25.

Mit der Umgebungsvariablen `P` für das absolute Verzeichnis dieser README im ausgecheckten Projekt im entpackten Nachweisordner ausführen.

```sh
python3 "$P/compare.py" --reference full
python3 "$P/compare.py" --after pilot --reference full --out pilot-check
python3 "$P/replay.py" --reference full --check
```

Für eine neue Messung in einem leeren Ordner `bash "$P/run.sh" "$OLD" "$FULL" 0` ausführen. OLD bezeichnet den ausgecheckten alten Stand, FULL den entpackten Ordner mit data, results.csv und formulas.csv. Die Klassenpfade beider Stände sind in run.sh beschrieben. Für die isolierte Gegenprobe ReplayCut.java mit dem neuen Klassenpfad kompilieren und replay.py mit `--cp` samt Zielverzeichnis und Klassenpfad ausführen. Die vier Haltepunktpaare beziehen sich auf die dokumentierten Läufe. Abweichende Budgetgrenzen bei neuen Läufen können andere Differenzen erzeugen.

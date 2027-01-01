# Wo verschwindet eine Formel?

## 1. Bestandsaufnahme vor dem Umbau

Ausgangspunkt ist `52ed095fdffba08ec3ef3031e8200c528177847d`. Diese Karte folgt dem Java-Code der wissenschaftlichen Gleichungssuche. Die [frühere Auswahlprüfung](../selection-audit/map.md) beschreibt einen älteren Stand. Die Tabelle trennt die Auswahl von Eltern für die weitere Suche, die Zulassung einer konkreten Formel und die Wahl einer Antwort. Alle drei können unterschiedliche Gewinner haben.

| Aufruf oder Übergabe im Ausgangsstand | Was wird entschieden? | Was ist danach noch rekonstruierbar? |
|---|---|---|
| `EquationSearchRequest.runJob`, `ScientificSearch.discover`, `SearchGrammar`, `SearchPlan`, `DiscoveryWork` | Datenform, erlaubte Sprache, Anbieter und Arbeitsanteile. `RegelsucheDiscovery.equations` führt zum Builder. | Plan und Grenzen sind bekannt. Ein ausgeschlossener Anbieter erzeugt keine Kandidaten. |
| `ScientificEquationSearch.discoverPlanned` sowie direkte Aufrufe über `discoverWithOptions`, `discoverWithEvidence`, `discoverRun` und `fitSample` | Mehrere Einstiege teilen sich den Fit. `sampledObservations` begrenzt intern auf 1.024 Beobachtungen. `ValidationDesign.split` trennt Fit und zwei Prüfmengen. | Der Fitfehler auf einer Teilmenge sagt nichts Sicheres über den Fehler auf sämtlichen Zeilen. Eine zusätzliche Begrenzung beim Aufrufer kann schon vorher wirken. |
| `initialCandidates`, `SearchGrammar.filter`, `EquationCandidatePipeline.fitProvider` | Startvorschläge und spätere Beiträge durchlaufen Sprach-, Größen-, Dubletten- und Arbeitsgrenzen. Ein Anbieter oder Fit kann scheitern. | Vor der ersten Meldung an `FormulaHistory` fehlt ein durchgehender Einzelnachweis. Anbieterzählungen lassen den betroffenen Baum offen. |
| `EquationCandidatePipeline`, `RecursiveFormulaSearch.consider` | Fit nach normalisiertem Fehler. Die Historie erhält erfolgreiche Fits bereits vor dem Kürzen der Arbeitsliste bzw. Population. | Ein ausgeschiedener Elternkandidat kann im Archiv weiterhin gewinnen. Welche Nachfolger er erzeugt hätte, bleibt offen. |
| `GraphSearch`, `CompositionSearch`, `RefinementArchive` | Auswahl passender Teilbäume, Kombinationen und Verfeinerungen unter Kapazitäts- und Abbruchgrenzen. | Ein Endbaum erklärt seine Entstehung aus konkreten Eltern und verworfenen Alternativen nur teilweise. |
| `ModelValidation.rank`, `EquationSearchResult.best` | Der schlechtere der beiden normalisierten Prüffehler erhält nach Anwendung einer Untergrenze einen Aufschlag von 1 % je Komplexitätseinheit. Ungültige Werte fallen heraus. | Die erste Position erklärt den Rang unter dieser Regel. Die einfachste akzeptable Formel und das Minimum des Messfehlers sind eigene Ziele. |
| `FormulaHistory.model`, `FormulaLeaders.Book.offer` | Nur archivierbare Formeln gelangen über diesen Weg ins Buch. Grammatik, identischer Baum und nicht endlicher Fehler können eine Aufnahme verhindern. Das Buch vergleicht den RMSE auf bekannten Zeilen. | Die Einträge erlauben eine erneute Bewertung. Aus dem Fehlen eines Eintrags lässt sich kein eindeutiger Grund ableiten. |
| `ScientificSearch.finish` | Eine Verfeinerung muss beide Prüfmengen bestehen. Beim äußeren Aufruf kann der Sieger der bekannten Daten die ausgegebene Formel ersetzen. | `bestFormula` und der erste Rang von `EquationSearchResult` können auseinanderfallen. Verschachtelte Suchen haben eine andere Übergabe. |
| `GroupedFormulaSearch.Study`, `bestAxis` | Zwei Durchläufe mit je drei Gruppenfalten entscheiden über Rezepte. Eine Einzelachse gewinnt den lokalen Vergleich. Vollständige Neuanpassungen werden nochmals geprüft. | Faltenmodelle und neu angepasste Formeln können andere Konstanten haben. Fehlgeschlagene Rezepte oder unterlegene Achsen fehlen im Endrang. |
| `AdaptiveFormulaSearch.Path`, `ApproximateStructure.fit` | Restfehler, ergänzende Mischungen und gemeinsame Anpassung wählen Bausteine. Die Struktursuche prüft vorbewertete Terme in Reihenfolge auf Zulässigkeit. | Eine nicht weiterverfolgte Kombination ist eine hypothetische Lösung. Die tatsächlich angepassten und weitergegebenen Formeln bilden die überprüfbare Menge. |
| `LearnedStructureSearch` | Arbeitsgrenzen und Gruppenfehler steuern die Eltern der nächsten Schicht. Ein eigenes Buch erhält Kandidaten vor der Breitenbegrenzung. | Ein lokal erhaltener Sieger muss die Übergabe an das Portfolio noch durchlaufen. |
| `PredictivePortfolio.Contest` | Zeitreserve, Neuanpassung, optionale Strukturen, Profile, Betriebsbereich, Einheiten und externe Prüfung entscheiden über die Zulassung. Ein Mittelwert dient als Rückfall. | Erst nach einheitlicher Umrechnung und Bewertung sind Fehler direkt vergleichbar. Die Portfolioeinträge bilden einen Ausschnitt der vorgelagerten Suche. |
| `ForecastSelection.assess`, `Policy.choose` | Je bis zu 96 Ränge für Validierung und bekannte Zeilen liefern abwechselnd höchstens 32 Kandidaten mit unterschiedlichen Vorhersagen. Die Prognose berücksichtigt unter anderem Kreuzvalidierung und Stabilität. | Ein besseres Minimum auf bekannten Punkten kann den Prognosevergleich verlieren. Auch eine fast identische Vorhersage kann vor diesem Vergleich ausscheiden. |

`RepeatedEquationValidation` nutzt einen eigenen Vergleich wiederholter Läufe. Graphvorschläge, Einzelverfeinerung, Rekonstruktion und Frequenzgesetze haben eigene Aufrufverträge. Ebenso sind die optionale Paarwahl in `FinalistSelection` und die Betriebsbereichsprüfung eigenständige Entscheidungen. Die Ausführung eines einzigen Messprotokolls deckt diese Varianten nicht automatisch ab.

## Prüffragen an jeder Übergabe

1. Ist die konkrete Formel samt Konstanten bereits beobachtet worden? Eine nicht begonnene Alternative zählt als unerforscht. Ein abgebrochener Versuch ohne Ergebnis ist ein eigener Fall.
2. Ist die Formel auf denselben Zeilen in denselben Einheiten mit derselben Zielfunktion zulässig bewertet worden? Ein Fit auf einer Teilmenge oder nach erneuter Anpassung ist eine andere Beobachtung.
3. Welche Rolle verliert sie? Für eine Kürzung der Elternliste und die Aufnahme in das Ergebnisarchiv müssen getrennte Aussagen möglich sein. Bei einer Dublette ist der erhaltene Vertreter entscheidend.
4. Wo liegt der letzte nachweisbare Übergang? Für einen Vergleich braucht es den Konkurrenten und das entscheidende Kriterium. Eine bloße Stufensumme oder ein fehlender Folgeeintrag lässt eine Lücke offen.
5. Erreicht der beste zulässige Messfehler die Ausgabe für genau dieses Ziel? Gleichstände gesondert ausweisen. Ein Treffer beim Minimum allein belegt noch keine lückenlose Erklärung aller übrigen Verwerfungen.

Die Identität eines konkreten Ausdrucks beweist keine algebraische Äquivalenz unterschiedlich geschriebener Formeln. Eine nachträgliche Referenzauswertung darf die Suche und ihre Reihenfolge nicht beeinflussen. Bei der Anpassung an alle Messwerte ist die Zielgröße die Beschreibung dieser Daten. Aussagen zur Vorhersage an unbekannten Punkten erfordern einen getrennten Versuch.

## Statische Vergleichsmessung

Im Repository mit Python 3, Git und JDK 25 ausführen. Statt `WORKTREE` lässt sich ein zweiter Commit angeben.

```sh
python3 research/benchmarks/architecture-flow/complexity.py 52ed095fdffba08ec3ef3031e8200c528177847d WORKTREE > complexity.json
```

Der Hauptvergleich `whole_package` umfasst alle produktiven Java-Dateien unter `regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific`, einschließlich neuer und gelöschter Klassen. `WORKTREE` erfasst auch neue Dateien vor dem Commit. `snapshot_sha256` kennzeichnet die beiden Paketstände. Tests, Messprogramme, andere Pakete und Oberflächen liegen außerhalb dieser Grenze. Eine Verlagerung über die Paketgrenze muss deshalb zusätzlich geprüft werden. `changed_union` benutzt auf beiden Seiten dieselbe Vereinigung der geänderten Dateinamen. `changed_files` zeigt die Einzelbeiträge.

| Kennzahl | Zählweise |
|---|---|
| `sloc` | Nicht leere physische Quellzeilen nach Entfernen von Kommentaren, einschließlich Klammern und Importen. Zeichen- und Textliterale bleiben beim Entfernen erhalten. |
| `decisions` | Im Syntaxbaum je ein Punkt pro if, Schleife, catch, ternärem Ausdruck, kurzschließendem Und oder Oder sowie je case-Label außer default. Initialisierungen außerhalb von Methoden zählen mit. |
| `sum_method_cc` | Näherung für zyklomatische Komplexität. Je ein Basispunkt pro Methode oder Konstruktor mit Quelltextkörper plus die zugehörigen Entscheidungen. Lambda-Ausdrücke im Methodenkörper zählen zur umgebenden Methode. Verschachtelte Methoden zählen separat. |
| `peak_method_cc`, `methods_cc_over_15` | Höchster Einzelwert mit Fundstelle und Anzahl der Methoden über 15. Die Schwelle dient dem Vergleich und ist keine Freigaberegel. |
| `repeated_lines` | Zeilenpositionen in wiederholten Blöcken aus mindestens sechs identischen aufeinanderfolgenden Codezeilen. Ignoriert werden Randabstände, Paket- und Importzeilen sowie reine Blockklammern. Auch die erste Kopie zählt. Überlappungen zählen je Position einmal. Dateiübergreifende Treffer erscheinen nur im gemeinsamen Vergleich. |

Die Summe steigt schon beim bloßen Aufteilen einer Methode um die neuen Basispunkte. Deshalb sind Entscheidungssumme, Spitzenwert, Wiederholung und Umfang gemeinsam zu lesen. Die Messung erfasst weder semantisch ähnliche Implementierungen mit umbenannten Variablen noch die Zeit, die jemand für die Fehlersuche braucht. Sie ist unabhängig von der Rechenzeit der 41 Suchläufe.

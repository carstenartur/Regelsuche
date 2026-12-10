# Breitere polynomiale Relationssuche für ganzzahlige Folgen

Der optionale Sucher liefert auf den vollständigen 10.000 TM-OEIS-Folgen **20 zusätzliche richtige Zehnerprognosen und drei zusätzliche Fehlprognosen**. Der alte Stand wird mit 2.651 Treffern und 204 Fehlern exakt reproduziert; der neue erreicht 2.671 Treffer und 207 Fehler. Ein allgemeiner Wettbewerbsvorsprung ist damit nicht belegt. Wegen der zusätzlichen Fehler bleibt die Erweiterung ausdrücklich optional.

[Vorab festgelegtes Protokoll](protocol.md) · [Primärer Vergleich](paired-summary.json) · [Alle 768 gepaarten Entscheidungen](paired-results.tsv) · [Vollständiger TM-Vergleich](full-summary.json) · [Alle 23 Änderungen](full-changes.tsv)

## Methode und Architektur

`SequenceGenerators.Limits.withPolynomialRelations()` aktiviert einen wiederverwendbaren Sucher im Mathematikmodul. Das Discovery-Modul fügt seine Prognosen erst nach allen bisherigen Entscheidungen hinzu. Die bestehende SDK-Schnittstelle liefert die Modelle mit ihren exakten Monomen und Koeffizienten über `Model.polynomialRelation()`. Bestehende Prognosen und ausdrücklich erkannte Konflikte behalten Vorrang.

Die bisherige implizite Suche prüft höchstens drei Monome bis Grad zwei und Ordnung vier. Der neue Weg reduziert Monomauswertungen inkrementell in zwei Primkörpern. Dadurch müssen nicht sämtliche Kombinationen aus bis zu acht Termen einzeln durchprobiert werden. Abhängige Spalten liefern polynomiale Relationsvorschläge; ihre führenden Monome beschneiden weitere Vielfache. Die feste Suchgrenze ist Grad drei und Ordnung sechs. Rationale Rekonstruktion liefert primitive ganzzahlige Koeffizienten mit Betrag höchstens 256. Die Ausgabe verlangt eine eindeutige ganzzahlige Wurzel, exakte Wiederholung sämtlicher Trainingsfenster und mindestens fünf getrennte Beobachtungen ohne zwischenzeitliche Korrektur.

Eine ungünstige modulare Rangstruktur kann Treffer verhindern. Sie kann keinen falschen Trainingszusammenhang durch die exakte Prüfung schleusen. Die beobachteten Werte bestimmen trotzdem keine mathematische Identität für alle künftigen Indizes. Insbesondere können falsche Gesetze einen kurzen Bestätigungsblock überstehen; die drei zusätzlichen Fehler zeigen dieses Risiko konkret.

Der größere Architekturansatz folgt der Untersuchung exakter verschwindender Polynome von Gec, Džeroski und Todorovski, [*Discovery of Exact Equations via Computing the Gröbner Basis*, Machine Learning, 21. Juli 2026](https://doi.org/10.1007/s10994-026-07112-z). Hier wird ein beschränkter Relationssucher implementiert. Er berechnet keine vollständige Gröbner-Basis und ist keine Reimplementierung des gesamten MoadeeB-Systems. Der erste Entwicklungsversuch mit vollständig ganzzahliger Elimination scheiterte am Aufwand beziehungsweise Zwischenwachstum der Koeffizienten; deshalb dienen Primkörper ausschließlich zur Kandidatenerzeugung.

## Vergleich bei gleichem Zeitlimit

Der vorab registrierte Versuch wählt 256 Fälle ausschließlich über den Hash ihrer Kennung. Alle Verfahren erhalten dieselben 25 anonymisierten Werte und dürfen innerhalb von fünf Sekunden auf einem logischen CPU-Kern zehn weitere prognostizieren. Das Original-Diofantos stammt aus dem bereits dokumentierten, unveränderten Autoren-Commit. Der Gesamtversuch läuft in vier voneinander unabhängigen 64er-Blöcken parallel; jede Aufgabe bleibt auf genau einem Kern.

| Verfahren | Zehn Werte vollständig richtig | Falsch | Enthaltung | Zeitüberschreitung |
| --- | ---: | ---: | ---: | ---: |
| Vorheriges SDK einschließlich aller drei älteren Optionen | 65 | 4 | 187 | 0 |
| Zusätzlich polynomiale Relationen | 66 | 4 | 186 | 0 |
| Original-Diofantos | 60 | 4 | 0 | 192 |

Bei beiden SDK-Profilen bleiben alle 256 gleichverteilten Zufallskontrollen ohne Prognose. Das ist eine begrenzte Negativkontrolle und kein Beweis gegen Überanpassung. Die vollständige TM-Nachprüfung enthält zusätzliche reale Fehlprognosen.

Die Medianzeiten im 256er-Lauf sind 7,55 ms, 10,21 ms und 5.004,22 ms in der Tabellenreihenfolge. Der letzte Wert enthält 192 Abbrüche am Zeitlimit. Er begründet keine pauschale Beschleunigung um einen entsprechenden Faktor. Die Start- und Aufwärmzeiten werden separat gespeichert; sie sind nicht Teil des Aufgabenlimits. Java und Python haben unterschiedliche Laufzeitumgebungen, und der Host wird gemeinsam genutzt. Der Versuch misst einen streng begrenzten Anwendungsfall; größere Diofantos-Budgets und ein direkter MoadeeB-Lauf fehlen.

## Vollständiger bekannter Korpus

Nach dem ersten Vergleich wurde **derselbe unveränderte Algorithmus** auf alle 10.000 bekannten TM-Folgen angewendet. Dieser ergänzende Lauf war nicht das vorab registrierte primäre Panel. Beide SDK-Profile behalten dieselben Grenzen. Alle alten Prognosen bleiben erhalten; 23 frühere Enthaltungen werden zu 20 Treffern und drei Fehlern.

| Profil | Richtig | Falsch | Enthaltung |
| --- | ---: | ---: | ---: |
| Bisheriges Portfolio | 2.651 | 204 | 7.145 |
| Mit neuer Option | 2.671 | 207 | 7.122 |

Das entspricht 26,51 % beziehungsweise 26,71 % Treffern. Der Fortschritt beträgt 0,20 Prozentpunkte; die Zahl falscher vollständiger Prognosen steigt um drei. Die veröffentlichten 26,8 % für MoadeeB werden damit nicht übertroffen. Die Protokolle des Papiers und dieses Laufs sind außerdem nicht als gleicher Rechenaufwand zu interpretieren. Die drei zusätzlichen Fehlprognosen betreffen A011851, A044951 und A055400.

Der Gesamtbetrag gemessener Aufgabenzeiten steigt von 16,76 auf 44,95 Sekunden. Die Medianzeit ist nach längerem Aufwärmen 0,513 beziehungsweise 3,016 ms. Das optionale Verfahren erkauft seine zusätzliche Abdeckung mit Arbeit; ein schnellerer Standard wird nicht behauptet. Vollständige [Referenzwerte](full-answers.tsv.gz), [alte Entscheidungen](full-baseline.tsv.gz) und [neue Entscheidungen](full-polynomial.tsv.gz) sind komprimiert beigefügt. Die SHA-256-Werte in den JSON-Dateien beziehen sich auf die entpackten Daten.

Der gesamte TM-Korpus war dem Projekt bereits bekannt. Eine neue Stichprobenreihenfolge macht ihn nicht zu einem unbekannten Datensatz. Dieses Ergebnis darf deshalb nicht als unabhängige Generalisierungsquote oder offizieller Wettbewerbsrang ausgegeben werden.

## Entwicklungs- und Fortsetzungsprüfungen

Der Kern rekonstruiert die bilineare Somos-5-Rekurrenz aus 30 Beobachtungen und trifft 15 weitere Werte; das bisherige vollständige Portfolio enthält sich an demselben Präfix. Bei nur 25 Beobachtungen enthält sich auch der neue Sucher. Ein weiteres Beispiel rekonstruiert eine affine Relation mit vier Termen. Ein eigener Test verlangt ausdrücklich ein kubisches Indexmonom bei `a(n)=2a(n−1)+n³`, einem negativen Anfangsindex und 20 exakten Fortsetzungswerten. Diese gezielten Tests belegen die implementierten Fähigkeiten und sind keine unabhängigen Wettbewerbsergebnisse.

Der zusätzliche Treffer A011795 aus dem 256er-Panel wurde erst nach Abschluss der Auswertung mit seiner [OEIS-Definition](https://oeis.org/A011795), `floor(binomial(n,4)/5)`, verglichen. Dieselbe aus 25 Werten gewonnene Prognose stimmt mit sämtlichen 976 weiteren Werten bis Index 1.000 überein. [Prüfergebnis](A011795-long.json) Diese weitere Nachprüfung ändert den Algorithmus nicht und ersetzt keinen allgemeinen Beweis. Der direkte Abruf längerer OEIS-Tabellen für alle 23 geänderten Fälle antwortete mit HTTP 403; eine vollständige lange Gegenprüfung wird daher nicht behauptet.

## Reproduktion

Gemessener Suchstand: Git-Commit `4c1adede73131125d82842a3709b0c111422572b`; die [SHA-256-Werte der gemessenen Quellen](source-manifest.json) binden den Algorithmus unabhängig von späterer Integration. Java: Temurin 25.0.5+8. Python: 3.12.16; pandas 2.2.3; SymPy 1.14.0; Diophantine 0.2.0. Hardware: AMD EPYC 9V74, je Worker ein logischer Kern; Java-Heap 256 MiB. Quell- und Datenbezug für Diofantos stehen in der [bestehenden Reproduktionsanleitung](../paired-diofantos/reproduce.md).

Vom Repository-Stamm aus, mit `TM` als gepinnter TM-OEIS-Datei, `DIO` als Ordner der originalen Python-Dateien, einem neuen `OUT` und `CORE` als erlaubtem logischem Kern:

```bash
mvn -pl regelsuche-discovery-sdk -am test -Dtest=PolynomialSequenceRelationsTest,PolynomialSequencePortfolioTest,SparseLagRootTest,SparseLagCompetitionTest,SequenceGeneratorsTest,SequencePortfolioTest,DelayedLinearRecurrenceTest,StepDifferenceProductTest -Dsurefire.failIfNoSpecifiedTests=false
study=docs/research/tm-oeis/polynomial-relations
paired=docs/research/tm-oeis/paired-diofantos
cp=$(find "$PWD" -type d -path '*/target/classes' | paste -sd: -)
mkdir -p "$OUT/classes"
javac -Xlint:all -Werror -cp "$cp" -d "$OUT/classes" "$paired/SequenceWorker.java"
cp="$OUT/classes:$cp"
python "$study/evaluate.py" prepare "$TM" "$OUT/panel"
python "$paired/compare.py" fit radix "$OUT/panel/inputs.tsv" "$OUT/baseline.tsv" --core "$CORE" --classpath "$cp"
python "$paired/compare.py" fit polynomial "$OUT/panel/inputs.tsv" "$OUT/polynomial.tsv" --core "$CORE" --classpath "$cp"
python "$paired/compare.py" fit diofantos "$OUT/panel/inputs.tsv" "$OUT/diofantos.tsv" --core "$CORE" --source "$DIO"
python "$study/evaluate.py" score "$OUT/panel/answers.tsv" "$OUT/report" "$OUT/baseline.tsv" "$OUT/polynomial.tsv" "$OUT/diofantos.tsv"
python "$study/long_check.py" --classpath "$cp"
```

Für die vollständigen 10.000 Fälle bei Vorbereitung und Auswertung `--count 10000` angeben und nur die beiden SDK-Arme ausführen. Für die Zufallskontrolle erzeugt `python "$study/evaluate.py" controls "$OUT/controls"` das getrennte Eingabe- und Referenzpaar. Die Auswertung liest Referenzen erst nach den Fit-Prozessen. Die Kernimplementierung verarbeitet ausschließlich Präfixe; sie erhält keine OEIS-Kennungen oder Datenbankverbindung.

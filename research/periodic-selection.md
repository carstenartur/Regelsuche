# Periodische Überdeckungen und geordnete Platzierungen

Beide Suchverfahren liegen in `de.regelsuche.math.algorithms.modular` im Modul
`regelsuche-math-algorithms`. Die Verfahren arbeiten ohne Primzahlannahmen.

## Auswahl von Restklassen

`ResidueCoverSearch.Request` erhält verschiedene vorzeichenbehaftete
`long`-Positionen und je Modul ein Kontingent. Zum Beispiel decken die
Klassen 1 modulo 2 und 0 modulo 3 die Positionen 0, 1 und 3 ab.

```java
var request = new ResidueCoverSearch.Request(List.of(0L, 1L, 3L),
        List.of(new ResidueCoverSearch.Quota(2, 1), new ResidueCoverSearch.Quota(3, 1)));
var budget = new IterationLimits(100_000, 1_000, 10_000);
var result = ResidueCoverSearch.search(request, budget, () -> false);
```

Der erste offene Punkt muss von einer noch wählbaren Klasse getroffen werden.
Er legt für jedes verbleibende Modul genau einen möglichen Rest fest.
Je Modul begrenzt die Summe der größten noch erlaubten Klassengrößen die
zusätzlich abdeckbare Punktzahl. Die Überschätzung bei Überschneidungen
ist für diesen Ausschluss sicher. Die iterative Rücknahme eines Zweigs
macht ausschließlich dessen zuvor erste Treffer wieder frei.

Bei einem Platz je Modul darf `repair` eine vollständige Anfangsbelegung
mit festem Zufallsstart und beschränkter Versuchszahl ändern. Fixierte
Moduli bleiben unangetastet. Pro Schritt wechselt eine bewegliche Klasse zu
einem offenen Punkt. Änderungen mit mehr Lücken werden mit abnehmender
Wahrscheinlichkeit akzeptiert. Eine erfolglose Reparatur ergibt
`UNAVAILABLE`, auch wenn die exakte Suche eine Lösung finden könnte.
`verify` kontrolliert Belegung, Kontingente und Abdeckung direkt.

## Platzierung mit Abstandsschranken

`PeriodicSelection.Request` verlangt genau `count` strikt steigende Punkte
im abgeschlossenen Intervall von null bis `maximum`. Optional ist der erste
Punkt null. Jede angegebene Periode muss mindestens eine freie Klasse
behalten. `Separation(j,d)` fordert für alle passenden Indizes
`x[i+j] - x[i] >= d`. Eine Lösung für vier Punkte, die Perioden 2 und 3
und einen Abstand von 6 über zwei Ränge ist 0, 2, 6, 8.

Für bereits verbotene Klassen setzt die Suche jede Position auf die kleinste
noch erlaubte Zahl, die alle Schranken zu früheren Positionen einhält.
Induktiv ist jeder Wert eine untere Schranke für den entsprechenden Rang
jeder Lösung des Teilproblems. Reicht das Intervall aus, wählt der
Algorithmus eine vollständig belegte Periode und prüft jede mögliche
auszulassende Klasse. Bereits aktive Verbote bleiben beim Zurücknehmen
eines überlappenden Verbots erhalten. Ein eigener Test kontrolliert
jede gefundene Belegung direkt. Die boolesche Fremdprüfung `verify`
gibt auch bei unzureichendem Prüfbudget `false` zurück.

## Grenzen und Reproduktion

Die exakten Suchen sind im schlechtesten Fall exponentiell. Die Platzierung
hält einen Zähler je Intervallposition. Die Überdeckung arbeitet mit
den gelieferten Punkten und benötigt kein Feld der Länge des größten
Moduls. Über `IterationLimits` und `CertificateWork` gelten Grenzen für
Arbeit, Zustandsgröße und Zeit sowie ein Abbruchsignal. Nur die vollständige
exakte Suche darf `IMPOSSIBLE` melden. Es gibt keinen exportierten Beweis
der Unmöglichkeit. Das SDK bleibt unverändert.

Der Vergleich umfasst 1 664 Fälle gegen die vollständige Enumeration von
Klassenmasken und 1 800 Fälle gegen die Enumeration aller Positionsmengen.
Zusätzliche Tests prüfen Rücknahme, falsche Belege, Abbruch und Überlauf.

```sh
mvn -pl regelsuche-math-algorithms -am test -Dtest=PeriodicSelectionTest,ResidueCoverSearchTest -Dsurefire.failIfNoSpecifiedTests=false
java regelsuche-core/src/test/java/de/regelsuche/docs/StrategyCodeReferences.java --check
```

Implementierung, Testentwurf und Dokumentation entstanden mit wesentlicher
KI-Unterstützung. Unabhängige Begutachtung und Laufzeitvergleich stehen aus.

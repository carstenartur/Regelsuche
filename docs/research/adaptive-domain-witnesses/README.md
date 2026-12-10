# Gezielte Suche nach undefinierten Vorhersagen

Die optionale Auswahl `selectForExtrapolation` untersucht unentschiedene
Formelintervalle jetzt gezielt auf konkrete Gegenbeispiele. Sie teilt den
vermuteten Einsatzbereich und verwirft nachweislich endliche Teilbereiche.
In den übrigen Bereichen prüft sie Mittelpunkte und Grenzen. Eine zusätzliche
Ablehnung verlangt eine tatsächlich nichtendliche Vorhersage. Ein lediglich
zu weites Intervall genügt nicht.

Die mathematische Umsetzung liegt im wiederverwendbaren Kern. Die bestehende
SDK-Schnittstelle bleibt erhalten. Der normale Suchmodus und seine Rangliste
werden nicht geändert. Die strenge Prüfung eines fachlich vorgegebenen
Bereichs mit `selectForBox` ist weiterhin eine separate Option.

## Grenzen

Die Suche untersucht höchstens 256 Teilbereiche bis Tiefe 64. Mehrdimensionale
Lücken, sehr tiefe Formeln und ungünstige Intervallabhängigkeiten können damit
unentdeckt bleiben. Kein gefundenes Gegenbeispiel bedeutet keine Bescheinigung
der Endlichkeit. Und eine endliche Formel kann weiterhin große Vorhersagefehler
haben. Die geschätzte Bereichserweiterung selbst bleibt eine Annahme.

Der bisherige Schutz praktisch exakt bestätigter Gesetze und die Grenze für
Verschlechterungen auf beiden Validierungsgruppen bleiben erhalten. Wenn keine
zulässige Alternative gefunden wird, behält die Heuristik ihre vorherige Wahl.
Nicht portable oder abweichende Auswertungsfunktionen erhalten keine aus ihrem
angezeigten Formelbaum abgeleitete Aussage.

## Festgelegter Mechanismustest

Das [Protokoll](protocol.md) wurde vor der Umsetzung in Commit `b3de206`
festgeschrieben. Es erzeugt 64 unabhängige Positionen für jeweils zwei
undefinierte und zwei gültige Formeln. Die Formeln sind bewusst konstruierte
Kontrollen; sie messen keinen Erfolg im externen Wettbewerb.

| Familie | Fälle | Bisherige feste Proben erkennen | Adaptive Suche erkennt |
|---|---:|---:|---:|
| Schmale negative Radikanden | 64 | 0 | 64 |
| Rationale Polstellen | 64 | 0 | 64 |
| Überall gültige Wurzeln mit positivem Zusatz | 64 | 0 | 0 |
| Überall gültige Betragsfunktion als Wurzel eines Quadrats | 64 | 0 | 0 |

Alle 128 ausgegebenen Gegenbeispiele wurden durch Auswertung ihrer Formel
bestätigt. Kein gültiger Kontrollfall wurde als undefiniert gemeldet.
Die [vollständigen 256 Einzelwerte](results.tsv) enthalten auch die Zeiten.
Auf diesem Arbeitsplatz dauerte die adaptive Prüfung insgesamt 0,096 Sekunden;
die Mediane lagen für die beiden ungültigen Familien bei 0,214 und 0,271 ms.
Das ist eine einzelne lokale Messung einschließlich Aufwärmeffekten und kein
fairer Laufzeitvergleich mit konkurrierenden Systemen.

20 gezielte Tests für mathematische Bereichsprüfung, Gegenbeispiele und
SDK-Auswahl bestanden mit Java 25 und aktivierter strikter Kompilierung.
Sie prüfen zusätzlich unveränderte Ranglisten, den Schutz exakter Gesetze,
Qualitätsgrenzen, extreme endliche Eingabebereiche und undurchsichtige Evaluatoren.

## Historische ERBench-Diagnose

Nach dem Festschreiben der Implementierung wird die bereits früher untersuchte
Stichprobe von 34 öffentlichen Ziehungen erneut ausgewertet. Das ist keine neue
blinde Stichprobe. `CompareDomainSelection.java` passt das Profil `shared` je
Ziehung einmal an und schreibt die bisherige und neue Auswahl fest, bevor
externe Prüfwerte geöffnet werden. Die Vergleichsklasse wird unverändert aus
dem Ausgangscommit `36ead748d6874662d1d519a31b1dc8da6eef7586` geladen und lediglich
in `LegacyExtrapolationSelection` umbenannt. Der eingefrorene Vergleich liefert **34/34 identische Modellauswahlen**, ohne
Enthaltung. Daher ändern sich auf dieser historischen Stichprobe weder die
Vorhersagen noch ihre Trefferraten. Der Mechanismusgewinn aus den konstruierten
Kontrollen überträgt sich hier nicht auf einen zusätzlichen numerischen Treffer.
Die [vollständigen Entscheidungen](historical-selections.tsv) enthalten die
Trainingsprüfsummen und beide Ausdrücke; ihre SHA-256-Prüfsumme lautet
`c3dd67a4e5e5429dbffc27f6ea079e73c5dbce35d1217ac7818e72eb4c7a5416`.
Die beiden Auswahlen wurden auf derselben Rangliste ausgeführt. Da jeweils
dasselbe Modellobjekt gewählt wurde, war kein erneutes Öffnen externer
Zielwerte notwendig. Die Laufreihenfolge ist fest und erlaubt keinen
Geschwindigkeitsvergleich.

## Reproduktion

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=FormulaDomainTest,FormulaDomainWitnessTest,GuardedDomainTest,ExtrapolationSelectionTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

`DomainWitnessPanel.java` wird mit den kompilierten Klassen von
`regelsuche-math-algorithms` und `regelsuche-core` auf dem Klassenpfad übersetzt.
Seine Hauptklasse `de.regelsuche.math.algorithms.scientific.DomainWitnessPanel`
erwartet den Ausgabepfad für die TSV-Datei. Der Mechanismustest benötigt weder
Netzwerkzugriff noch zusätzliche Bibliotheken.

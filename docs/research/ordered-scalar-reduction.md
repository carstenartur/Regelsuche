# Geordnete Akkumulatoren ohne temporäres Ergebnisarray

`OrderedScalarReduction` beschreibt eine andere Optimierung als
`ScratchReuse`: Eine äußere Termschleife aktualisiert für jeden Ausgabeblock
ein oder mehrere unabhängige Zellen eines privaten, anfangs mit null
initialisierten Arrays. Erst danach liest eine Abschlussoperation jede
Zelle genau einmal. Im Kandidaten liegt die Blockschleife außen; ein bis
acht lokale `int`- oder `long`-Werte ersetzen die jeweiligen Arrayzellen.

Der unabhängige Prüfer verlangt dieselbe Skalarbreite, dieselbe Anzahl von
Zellen je Block, die vollständigen Schleifenachsen und den Übergang von
privatem Array zu lokalen Werten. Pro Zelle bleiben alle Termschritte in
derselben Reihenfolge. Es wird weder neu geklammert noch verbreitert; auch
Java-Überläufe und eine leere Termsammlung behalten ihren Wert. Der
Algorithmus erlaubt beliebige reine Updates, nicht nur kommutative Summen.

Der Beleg ist ausdrücklich **bedingt**. Der Java-Consumer muss folgende
Pflichten selbst belegen oder einen konkreten Aufrufvertrag einholen:

- Alle schnellen Zugriffe einschließlich Abschlussoperation sind gültig.
- Eingaben, Zeilenreferenzen und Grenzen bleiben während des Aufrufs stabil.
- Ausgabezellen sind von sämtlichen Eingaben getrennt und exklusiv benutzt.
- Es gibt keine sichtbaren Zwischenzustände, Rückrufe, volatilen Zugriffe
  oder Beobachtung der Identität des privaten Arrays.
- Die entfernte Allokation darf nicht als Allokationsfehler beobachtet werden.

Eine Null-/Längen-/Aliasprüfung belegt die letzten drei Pflichten nicht.
Insbesondere sind `final`-Arrayreferenzen kein Beleg unveränderlicher Inhalte.
Nichtfinale Zugriffsmethoden können überschrieben sein; ihre geprüfte
Quellimplementierung gilt nur bei nachgewiesenem Dispatch, etwa einer
exakten Laufzeitklasse. Für ungültige oder überlappende Arrays soll der
Consumer die Originalanweisung unverändert als Rückfallpfad erhalten.

Die Variante für stabile Eingaben und exklusive Ausgabe muss getrennt vom
allgemeinen Mathematikmodus gewählt werden und standardmäßig aus bleiben.
Aktuelles MLKEM und MLDSA stellen veränderliche Koeffizientenarrays bereit.
Die Form ihrer Akkumulatoren allein erlaubt daher keine automatische
Anwendung. Ein nachgewiesener Aufrufkontext oder ausdrücklicher zusätzlicher
Vertrag ist erforderlich.

## Kontrollen und Evidenzgrenze

Der Test vergleicht beide Ausführungsordnungen unabhängig über 784 Formen
(zwei Skalarbreiten, acht Blockbreiten, je sieben Term- und Blockzahlen).
Ein absichtlich nichtkommutatives Update mit Überlauf prüft den Erhalt der
Termreihenfolge. Veränderte Breite, Blockzahl, Speicherdarstellung, Reihenfolge
und fehlende Guards werden zurückgewiesen. SDK-Kontrollen prüfen Delegation,
Budget und Abbruch. Es wird keine gemessene Zeit- oder Allokationsverbesserung
für MLKEM oder MLDSA behauptet.

```sh
mvn -pl regelsuche-math-algorithms -Dtest=OrderedScalarReductionTest test
mvn -pl regelsuche-optimization-sdk -Dtest=OrderedScalarReductionSdkTest test
```

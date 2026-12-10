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

## Qualifizierte Quellkandidaten

Der zusätzliche Sandbox-Consumer `JavaScalarAccumulator` erzeugt inzwischen
beide tatsächlichen Akkumulatorvarianten aus `bcgit/bc-java` am Commit
`156bb51e412b7a2d087282b0fd53c2122a2653ef`. Seine Standardüberladung lehnt
beide Quellen ausdrücklich ohne den zusätzlichen Aufrufvertrag ab. Erst der
getrennte Vertrag für stabile Eingaben, stabile Referenzbindungen, exklusive
Ausgabe und ausreichenden Heap erlaubt den manuellen Kandidaten.

Der Quellprüfer untersucht Getter- und Reduktionskörper, bindet virtuelle
Getter über exakte Laufzeitklassen und prüft vor jeder schnellen Ausgabe
Nullwerte, sämtliche benötigten Längen und Ausgabe-/Eingabe-Aliase. Andere
Fälle laufen durch den unveränderten Originalbereich. Der gemeinsame
Initialisierungsbeleg aus `ScratchReuse` wird dafür nicht wiederverwendet.

`MlCurrentAccumulatorTest` kompiliert die vollständige Abhängigkeitshülle
des gepinnten Upstreams und die Original-/Kandidatentypen getrennt mit
strikter Java-8-Kompatibilität. Über alle drei Parametersätze von MLKEM und
MLDSA vergleichen 480 Fälle je Arm gültige Eingaben, Aliase und beschädigte
Arrays. Unabhängige BigInteger-Orakel prüfen überlaufende Summen und die
unveränderten Plantard-/Montgomery-Abschlüsse; Fehlerfälle vergleichen den
Exceptiontyp und die vollständige, gegebenenfalls teilweise geschriebene
Ausgabe. Die ungemessenen Kandidaten sind keine Änderung der BC-Defaults.
Ein Produktionsnachweis des Aufrufvertrags und vollständige KEM-/Signatur-
Vergleiche bleiben offen.

Die Quellenprüfung trennt dabei zwei weitere Grenzen ausdrücklich. Ein
effektfreier Methodenrumpf beweist noch keine unbeobachtbare Initialisierung
seiner Klasse: Default-Methoden-Interfaces und synthetischer Assertion-Zustand
können zusätzliche Arbeit auslösen. Solche Utility-Owner werden abgewiesen.
Ein konstanter Zahlenwert erlaubt außerdem nicht, einen möglicherweise
effektvollen Wert-Receiver seines Quellausdrucks zu entfernen.

Für ein privates Getter-Array wird kein vollständiger Nichtnullbeweis aus
Konstruktoren, `final`, Deserialisierung oder Finalisierung behauptet. Nur die
quellgeprüfte effektfreie Vorprüfung fängt `java.lang.NullPointerException`
ab und wählt danach den unveränderten Originalbereich. Rechnung und Rückfall
liegen außerhalb dieses Catchs. Gegenproben mit nullen privaten Arrays und
einem vor seiner Arrayzuweisung reentrant benutzten Receiver vergleichen
zusätzlich die ursprüngliche Exception-Nachricht und Ausgabe. Die rekursive
Indexprüfung und wiederholte Owner-Prüfungen werden gemeinsam budgetiert.

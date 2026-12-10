# Gemeinsame rationale Nenner im normalen Discovery-Zugang

## Hypothese und bisherige Lücke

Die Herleitung eines gemeinsamen Polynoms aus quadratischen und kubischen
Nennern war bereits generisch. Ihre einzige produktive Regelsuche-Anbindung
war jedoch `RationalDenominatorSdk`; der gewöhnliche Discovery-Zugang erzeugte
solche Pläne nicht aus mehreren Originalausgaben. Die vorhandenen
`RationalDenominatorSearch.search`, `inferAndSearch` und `verify` reichen aus,
um diese Lücke ohne eine zweite Algebra oder Suchmaschine zu schließen.

## Originalmodell und automatische Suche

`program-plan@v1` akzeptiert zusätzlich `RationalOutputs`. Die Eingabe enthält
eine gemeinsame Variable, benannte Ausgaben und die aufsteigenden
Koeffizienten ihrer **ursprünglichen** Zähler und Nenner. Jede Ausgabe bedeutet
eine getrennte dichte Horner-Auswertung von `N_i(x)` und `D_i(x)`, gefolgt von
`N_i(x) * inverse(D_i(x))`. Die Reihenfolge und alle Zähler bleiben erhalten.
Die Eingabe enthält weder ein gemeinsames Basispolynom noch einen Zielplan.

Koeffizienten gehören ausdrücklich zu `(Z/mZ)[u]/(u²+1)`. Reelle Koeffizienten
haben den Imaginärteil null. `ExplicitModulus` bindet das ursprüngliche Modell
an einen bekannten Modulus. `RuntimeModulus` benennt einen noch nicht gebundenen
Laufzeitmodulus und fordert ausdrücklich eine bedingte Inferenz an.

Der bestehende Provider zählt alle geordneten Original-Nennerpaare auf.
Passende Grade veranlassen den vorhandenen Kern, aus den Originalkoeffizienten
`A=H²` und `B=H³` herzuleiten und unabhängig zu prüfen. Bei ungebundenem Modulus
verwendet er die bestehende Rest-GGT-Inferenz. Aus gültigen Paaren wählt der
Provider den Plan mit den kleinsten vollständigen Strukturkosten. Der erzeugte
`SharedDenominator` bindet den Kernplan an die beiden ursprünglichen
Ausgabeindizes. Alle übrigen Ausgaben bleiben Teil desselben Originalmodells.

Die unabhängige Kandidatenprüfung wiederholt die Polynom- und Schrittprüfung,
bindet sie erneut an genau diese Originalausgaben und berechnet die
Operationszählungen und Kosten neu. Sie übernimmt keine vom Kandidaten
behauptete Gleichheit oder Kostenverbesserung. Ein veränderter Modulus,
Vertauschen der Ausgabeindizes, falsche Schritte oder erfundene Zählungen
reichen nicht für ein Zertifikat.

Der Slice optimiert ein Nennerpaar pro Region. Er ist keine allgemeine
Faktorisierung rationaler Ausdrücke und behauptet weder beliebige gemeinsame
Nenner noch eine globale optimale Mehrpaar-Auswahl. Nichtmonische Nenner und
andere Potenzverhältnisse bleiben außerhalb der bestehenden Kernfamilie.

## Definitionsbedingungen und Auswahlgrenze

`UNIT_DENOMINATORS` bleibt eine offene Aufruferpflicht. Für einen ursprünglichen
Nennerwert `a+b*u` bedeutet sie `gcd(a²+b²,m)=1`. Ein bloß von null verschiedener
Wert genügt nicht; etwa `1+2u` hat modulo 5 die Norm null. Für ein geeignetes
`H` haben `H`, `H²` und `H³` denselben Einheitenbereich.

Bei Inferenz kommt `RUNTIME_MODULUS_MATCHES_PLAN` hinzu. Der genaue gefundene
Modulus steht im Zielplan. Die Eingabe bleibt ein Modell mit ungebundenem
Modulus; der Anbieter ergänzt dessen Spezifikation nicht stillschweigend.
Die Beispielnenner `[9,6,1]` und `[5,5,9,1]` liefern den Vorschlag 22. Dieselben
ursprünglichen Ausdrücke sind modulo 7 kein Beleg für den erzeugten Plan.

Ohne diese Pflichten bleibt der gewöhnliche Runner bei `INCONCLUSIVE`, ohne
ausgewählten Kandidaten oder bestätigtes Zertifikat. Ausdrückliche Annahmen
ergeben höchstens `CALLER_CONTRACT`. Gegenbeispiele ergeben eine Ablehnung.
Auch ein bestätigtes Modellzertifikat hat `authorizesJavaRewrite() == false`.
Konkrete Java-Quelloperationen, Ausnahmen, partielle Ausgaben, Aliase und
beobachtbare Effekte benötigen weiterhin eigene Quellbelege.

## Vergleichbare Kosten und gemeinsames Budget

`RationalWeights` nennt Preise für Addition, Multiplikation, Quadrat und
Inversion. Der neutrale Standard ist jeweils 1. Dasselbe Profil wird auf
beiden Seiten angewandt; es enthält keine Bibliotheks- oder Moduluskonstanten.
`SharedDenominator` weist die vollständigen ursprünglichen und veränderten
`RationalOperations` aus. Jede Horner-Stufe zählt eine Addition und eine
Multiplikation. Jeder ursprüngliche Output zählt eine Inversion und die
abschließende Zählermultiplikation. Im Ziel werden nur die beiden ausgewählten
Nennerauswertungen durch die einmalige Basisauswertung und den tatsächlich
geprüften Schrittplan ersetzt.

Die gewichtete Summe geht als arithmetische Strukturgröße in die allgemeine
`Cost` ein; zusätzlich bleibt die ungewichtete Anzahl der Rechenoperationen
als Codegröße sichtbar. Original und Ziel verwenden dieselben übergeordneten
Programmgewichte. Gleichstand und Verschlechterung behalten das Original.
Einheiten- und Modulusbedingungen werden daneben ausdrücklich ausgewiesen.
Da dieser Modellplan keinen Java-Guard erzeugt, sind dies keine gemessenen
Guard-, Backend-, Allokations- oder Laufzeitkosten.

Quellinspektion, Paaraufzählung, alle Kernaufrufe, Rangfolge und erneute
Prüfung teilen das vorhandene Konto pro Run. Bereits verbrauchte Kernarbeit
wird vor einer nachträglichen Abbruchprüfung zurückgebucht. Behaltene Pläne
belegen auch während weiterer Paarsuchen Speicherbudget. Ein Abbruch nach
einem gefundenen Paar darf dieses nicht ohne abgeschlossene Auswahl und
erneute Prüfung bestätigen.

Der geschlossene Transport begrenzt diese Familie zusätzlich auf 16 Ausgaben,
257 Koeffizienten pro Polynom und 4096-Bit-Skalare. Numerische Unterklassen
werden vor virtuellen Arithmetikaufrufen zurückgewiesen. Die bestehenden
Grenzen für gesamte JSON-Größe, Tiefe, Arbeit, Zeit und Speicher gelten weiter.

## Nicht bibliotheksspezifische Kontrollen

Die Tests verwenden den registrierten Provider über
`RegelsucheDiscovery.forRegistration`, einschließlich normalem Transport und
Evidenzexport. Eigenständige Koeffizientenfaltung und Punktinterpretation
vergleichen Sensorquotienten, umgeordnete Ausgaben und quadratische rationale
Funktionen über Prim- und Kompositmoduli. Eine zweite, günstigere Nennerfamilie
prüft die automatische Paarwahl. Zähler und weitere Outputs werden mitgeprüft.
Negative Kontrollen betreffen Nicht-Einheiten, falschen Modulus, manipulierte
Schritte und Kosten, fehlende Pflichten, Budget, Unterbrechung sowie fehlenden
Strukturgewinn. Die Kontrollen enthalten keine Bouncy-Castle-Namen oder Pins.

```bash
mvn -pl regelsuche-discovery-sdk -am test \
  -Dtest=RationalProgramDiscoveryTest,ProgramPlanDiscoveryTest,ProgramPlanCliTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Das Ergebnis betrifft automatische Auffindbarkeit und bedingte exakte
Modellgleichheit. Es ersetzt keine Quellprojektion oder Laufzeitqualifikation.

Der gezielte Gate bestand mit Temurin 25.0.5+8 und Maven 3.9.16: sieben neue
rationale Kontrollen, neun vorhandene Programm- und ein vorhandener CLI-Test
waren grün, ebenso alle zwölf Reaktormodule. Der Lauf dauerte 15,8 Sekunden;
das ist Testlaufzeit, kein Leistungsbeleg für die Zielprogramme.

Die anschließende Integration mit der aktuellen Kernfassung und der
Web-Workbench bestand **23 Tests in 21 Reaktormodulen**, ohne Fehler oder
ausgelassene Tests. Dazu wurde dieselbe Auswahl um
`DiscoveryDomainWorkbenchTest` ergänzt und über `-pl app -am` ausgeführt.
Der neue rationale Kernadapter und seine Testklasse sind in den tatsächlichen
Eingabelisten der strikten `-Xlint:all -Werror`-Kompilation enthalten.

# Integrale Mehrteilchendynamik: begrenzter Kern und Transfer

Stand: 10. Dezember 2026. **Experimenteller Opt-in-Kern; keine zusätzliche offizielle DiscoverPhysics-Wertung.**

Der neue Java-Kern identifiziert eine begrenzte Klasse radialer Mehrteilchenkräfte aus vollständigen beobachteten Positions- und Geschwindigkeitsbahnen. Er kann gemeinsame oder unterschiedliche Quellengewichte, eine Abhängigkeit von der Zielmasse und ein affines Körperfeld auswählen. Die Auswahl hält jeweils eine ganze Trajektorie zurück. Eine mögliche unbewegte Quelle wird aus Beobachtungen erkannt, als konkurrierende Hypothese geprüft und als zusätzlicher Parameter gezählt. Der SDK-Einstieg `RegelsucheDiscovery.discoverParticleDynamics` delegiert ohne weitere Mathematik.

## Informationsgrenze und vorab festgelegter Versuch

Das [Protokoll](protocol.md) wurde in `c044508` vor der Implementierung festgelegt. Die zusätzlichen numerischen Details sowie alle Generatoren und der Lerner wurden in `88db5e2` vor dem ersten Lauf des Transferpanels eingefroren. Dieser Commit enthält bereits sieben erfolgreiche Maven-Tests. Die drei synthetischen Familien sind bewusst durch den Suchraum darstellbar. Sie prüfen Fähigkeit und Implementierung; sie sind kein zufällig gezogenes oder verblindetes Entdeckungsbenchmark.

Für jede Familie werden vier Trajektorien mit je 61 Messungen angepasst. Das Modell vergleicht die radialen Potenzen 1 und −1, die Weichzeichnungen 0 und 0,1, zwei Intervalle pro Integralfenster und höchstens 128 Strukturen. Die Vergleichsvariante erlaubt nur gemeinsame Quellengewichte ohne Körperfeld, unter sonst gleichen Beobachtungen, Massenexponenten und Integrationsregeln. Der tatsächliche Aufwand beträgt 16 statt 128 Strukturen, da weniger Strukturen zugelassen sind; dies ist eine Modellklassenablation, kein gleicher Rechenbudgetwettbewerb.

Anfangszustände aus Seed 20261211 werden erst erzeugt, nachdem beide Modelle anhand des Trainingsseeds 20261210 eingefroren wurden. Massenabhängige Testfälle verwenden andere positive Massen. Acht neue Anfangszustände je Familie und Rauschstufe ergeben 48 Testzustände und **96 Modellprognosen**. Alle 96 sind endlich; es gab keine fehlgeschlagenen Fälle oder Enthaltungen. Eine zusätzliche ballistische Prognose verwendet dieselben Anfangszustände. Die Zielgröße ist der mittlere quadrierte Positionsfehler pro Teilchen nach 2,4 Zeiteinheiten. Sie ist keine offizielle normierte DiscoverPhysics-Metrik.

## Gemessene Fehler

Die [96 Einzelwerte](results-v1/transfer.tsv) und [zwölf vollständig exportierten Modellbeschreibungen](results-v1/models.tsv) bleiben erhalten. Die Standardabweichung des unabhängigen gaußschen Beobachtungsrauschens betrifft sowohl Positionen als auch Geschwindigkeiten.

| Synthetische Familie | Rauschen | Voller Kern: mittlerer Fehler | Gemeinsame Quellen ohne Feld | Ballistisch |
| --- | ---: | ---: | ---: | ---: |
| Harmonische gemeinsame Quellen | 0 | 4,67 × 10⁻¹⁰ | 4,67 × 10⁻¹⁰ | 0,733 |
| Harmonische gemeinsame Quellen | 10⁻⁴ | 1,04 × 10⁻⁹ | 1,04 × 10⁻⁹ | 0,733 |
| Feste Quelle, Massenabhängigkeit, affines Feld | 0 | 1,28 × 10⁻⁸ | 1,65 | 5,21 |
| Feste Quelle, Massenabhängigkeit, affines Feld | 10⁻⁴ | 0,00621 | 2,10 | 5,21 |
| Nichtlineare unterschiedliche Quellen | 0 | 6,16 × 10⁻¹⁵ | 3,05 × 10⁻⁴ | 0,00460 |
| Nichtlineare unterschiedliche Quellen | 10⁻⁴ | 1,55 × 10⁻⁸ | 3,06 × 10⁻⁴ | 0,00460 |

Der volle Kern ist auf allen 48 Zuständen genauer als ballistische Bewegung. Auf den 32 Zuständen der beiden strukturell reicheren Familien ist er genauer als die eingeschränkte Variante; auf den 16 harmonischen Zuständen sind die Gesetze und Fehler gleich. Die nichtlineare Referenz verwendet einen unabhängig implementierten RK4-Integrator; die Prognose verwendet Velocity Verlet. Die beiden anderen Referenzen sind analytisch.

Der volle Fit benötigte in diesem einzelnen Prozess zwischen 0,056 und 0,251 Sekunden; diese Werte enthalten Reihenfolge- und Aufwärmeffekte und begründen keine allgemeine Laufzeitaussage. Modellbeschreibungen bewahren die genaue Struktur, Koeffizienten und Zeiten.

## Sichtbare Grenzen und negative Befunde

- Schon das kleine Rauschen von 10⁻⁴ verhindert im festen Quellenfall die strenge Stationaritätserkennung. Die Positionsfehler steigen von 1,28 × 10⁻⁸ auf 0,00621. Die gefundene mobile Ersatzquelle ist damit deutlich schlechter als im sauberen Fall, obwohl sie die beiden Vergleichsmodelle übertrifft. Die viel größere Veranstalter-Rauschstärke wurde hier nicht geprüft.
- Ganze zurückgehaltene Trajektorien und die Einfachheitsregel vermeiden bei den harmonischen Daten zusätzliche Quellengewichte. Sie garantieren jedoch keine exakte Struktur: Bei sauberen nichtlinearen Daten wählt der Kern ein numerisch winziges zusätzliches affines Feld. Trapezfehler können durch überflüssige Terme erklärt werden. Numerische Güte ist kein symbolischer Identitätsbeweis.
- Einzelne Quellengewichte sind an die beobachtete Teilchenreihenfolge gebunden. Eine Permutation verlangt dieselbe Permutation des Gesetzes. Neue Anfangszustände und Massen sind möglich; eine neue Teilchenzahl oder nicht beobachtete Quellen sind nicht automatisch abgedeckt.
- Die Integration ist begrenzt und weist nichtendliche Zustände ausdrücklich zurück; sie ist weder eine Fehlerschranke noch für jede steife oder nahe kollidierende Bahn stabil. Es werden höchstens 100.000 feste Schritte ausgeführt.
- Fit und Integration prüfen kooperative Unterbrechungen an ihren äußeren Arbeitsschritten. Eine `CancellationException` erhält den Interruptstatus des aufrufenden Threads. Diese nach dem historischen Transferlauf ergänzte Abbruchbehandlung verändert ununterbrochene Fits nicht.
- Der Fit begrenzt Teilchen, Dimensionen, Messungen, Trajektorien, Bilanzzeilen und Strukturen. Bei Rangmangel erfolgt keine scheinpräzise Lösung. Derzeit werden keine gemischten radialen Kerne, zeit- oder geschwindigkeitsabhängige Kräfte identifiziert.

## Öffentliche Eingabeverträge

Die gepinnten [Ring-Anweisungen](https://github.com/SampsonML/DiscoverPhysics/blob/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5/PhysicsSchool/prompts/circle_instructions.md) liefern beobachtete `positions` **und** `velocities` mit Form `(T, 11, 2)`. Die [massenbehafteten Proben-Anweisungen](https://github.com/SampsonML/DiscoverPhysics/blob/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5/PhysicsSchool/prompts/probes_with_masses_instructions.md) liefern beide Reihen mit Form `(T, 26, 2)`, saubere `particle_masses` und die Hintergrund-Anfangszustände. Der Kern verlangt keine verborgenen rauschfreien Geschwindigkeiten. Der inzwischen separat eingefrorene [Originallauf](public-v1.md) prüft alle drei Adapter tatsächlich: zwölf endliche Bewertungen, Ringfall 4/4 unter der öffentlichen Trajektoriengrenze, beide massenbehafteten Welten 0/4. Dies ist ein konkreter Fähigkeitsgewinn mit klaren verbleibenden Genauigkeitslücken.

Der tatsächliche `_NoisyExecutorMixin` im [Originalexecutor](https://github.com/SampsonML/DiscoverPhysics/blob/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5/ScienceAgent/scienceagent/executor.py) verwendet unabhängige RNG-Ströme mit Positionsrauschen σ und Geschwindigkeitsrauschen **σ/Δt**, wobei Δt der mediane Abstand der verlangten Messzeiten ist. Der synthetische Versuch oben verwendet dagegen dieselbe Standardabweichung für Positionen und Geschwindigkeiten. Seine Rauschstufe und Ergebnisse dürfen deshalb nicht als Resultat des öffentlichen Beobachtungsprotokolls ausgegeben werden.

## Reproduktion und Kontrollen

Java 25 und Maven mindestens 3.9.9:

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am test \
  -Dtest=ParticleDynamicsTest,ParticleDynamicsDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false
java -Xmx384m \
  -cp regelsuche-math-algorithms/target/classes:regelsuche-math-algorithms/target/test-classes \
  de.regelsuche.math.algorithms.scientific.ParticleDynamicsStudy /tmp/particle-dynamics-results
```

Die sechs Kerntests und der SDK-Test prüfen analytischen sowie unabhängigen RK4-Transfer, veränderte Massen, eine nur durch Symmetrie ruhende Mitte, ballistische Bewegung, singuläre/unterbestimmte Beobachtungen, affine Koordinatentransformation und Teilchenpermutation, unveränderliche Arrays sowie physikalische Eingaben und Integrationsgrenzen. Die angegebenen Protokoll- und Code-Commits binden den historischen Versuch; spätere Änderungen benötigen einen eigenen Ergebnisordner.

Nach der unabhängigen Review kamen ein gezielter Abbruchtest mit Erhaltung des Interruptstatus sowie ein Test für die begrenzte Auswahl nach endlichen Beschleunigungsunterschieden hinzu. Der SDK-Selektor ist eine Heuristik ohne zertifizierten Informationsgewinn; gleiche Prognosen liefern keine Auswahl, singuläre Angebote werden übersprungen und echte Gleichstände behalten das erste Angebot. Die historischen Transferdateien wurden dabei nicht neu geschrieben. Damit bestehen acht Kern- und ein SDK-Test.

## Separater Folgeversuch mit schwachen Positionsbilanzen

Die anschließende [Dreiarm-Studie](public-v2.md) verwendet neue Seeds und identische Messbänder je Welt/Seed. W8 liefert in vier von sechs Paaren kleinere Fehler als jeder Geschwindigkeitsarm, erreicht aber nur 1/6 Trajektorienbestehen gegenüber jeweils 2/6. Es verliert je einen bisherigen Schwellentreffer. W8 bleibt daher **opt-in**; Default ist weiterhin die Geschwindigkeitsbilanz mit zwei Intervallen. Der zusätzliche Invarianz-/Transfertest und die fünf Tests des schwachen Kernbausteins ergeben zusammen mit den bisherigen Tests 15 gezielte Java-/SDK-Prüfungen. Vollständige historische Trial- und Quellbytes sind [kompakt archiviert und wiederherstellbar](evidence-packaging.md).

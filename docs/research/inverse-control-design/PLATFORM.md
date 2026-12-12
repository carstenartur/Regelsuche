# Portierbare inverse Steuerung mit expliziter Trajektorienannahme

## Hypothese und Umfang

Punktweise zulässige Kontrollen und eine erfolgreich beendete Integration
reichen für eine akzeptierte Zieltrajektorie nicht aus. Ein gebundener Request
kann Konstruktion, unabhängige Prüfpunkte, Genauigkeitsentscheidung und
Fehlerzustände in einem überprüfbaren Ablauf zusammenhalten.

`InverseControlDiscovery` in `regelsuche-discovery` komponiert die vorhandene
inverse Konstruktion und den vorhandenen RK4-Auswerter. Es gibt keinen zweiten
Integrator, keinen skalaren `EquationModel`-Adapter für einen Zeitplan und
keine Abhängigkeit vom SDK im inneren Modul. Die numerische Aussage bleibt auf
die deklarierten Prüfpunkte und Integrationsgrenzen beschränkt.

## Quellen und eigene Anpassungen

Erica Paul, Wai Chun Wong, Gregory J. Chaplain, Jensen Li und Simon A. R.
Horsley (2026), *Inverse-designed acoustic scattering through time-varying
oscillator dynamics*, [arXiv:2612.12898v1](https://arxiv.org/abs/2612.12898v1),
liefert in Abschnitt II.1, Gleichungen (9) und (10), die inverse affine
Kontrollbedingung. Appendix A, Gleichung (14), motiviert die skalierte
Referenzabweichung. [Versionierter Volltext](https://arxiv.org/html/2612.12898v1).

Regelsuche verwendet das Modell
`x'' + damping(t) x' + stiffness(t) x = forcing(t)` mit explizit gegebener
Anregung. Endliche Kontrollboxen, begrenzte duale Projektion, lineare
Zeitplaninterpolation, Ressourcenbuchung, portable Formelbäume und die
abschließende endliche RMS-Entscheidung sind die hier dokumentierte
Implementierung. Akustische Rückkopplung, Verzögerungen, räumliche Ausbreitung
und die Übertragungsfunktionsapparatur des Papers werden nicht nachgebildet.
Die neuen Tests sind keine unabhängige Replikation des akustischen Experiments.

## Ein Request, eine Anregung, drei getrennte Aussagen

`InverseControlDiscovery.Request` enthält:

- eine Quellkennung und vier portable `ScientificFormula`-Bäume für
  Position, Geschwindigkeit, Beschleunigung und Anregung über Zeitspalte null;
- Konstruktionszeiten, Anfangszustand, neutrale `BoxBounds`, Referenz und Skalen;
- die ursprünglichen `InverseOscillatorDesign.Options` sowie optional explizite
  Kontrolländerungsgrenzen und die Grenzen der gemeinsamen Zeitplanprojektion;
- unabhängige Validierungszeiten, `MultipleShooting.EvaluationOptions`,
  gemeinsame `IterationLimits` und einen expliziten maximalen Positions-RMS.

Die Validierung deckt dasselbe geschlossene Zeitintervall ab und enthält
mindestens einen inneren Zeitpunkt außerhalb des Konstruktionsrasters.
Die API erlaubt höchstens 16.384 Konstruktionspunkte und 1.024
Validierungspunkte. Die tatsächlichen Limits im Request können enger sein.
Der 513-Punkte-Test ist eine dichte Prüfung des konkreten Testfalls; die API
behauptet nicht, dass jede zulässige Rasterwahl ausreichend dicht ist.

Die Zielableitungen werden ausdrücklich geliefert oder über
`ScientificDerivatives.differentiate` aus genau einem portablen Positionsbaum
vorbereitet. Der Adapter benutzt den vorhandenen Kerndifferenzierer, bewahrt
seine Annahmen und prüft konservativ die endliche, glatte Auswertbarkeit auf
dem angegebenen Intervall. Unterstützt sind rationale Verknüpfungen, Potenzen,
Sinus, Kosinus, Exponentialfunktion, natürlicher Logarithmus und Quadratwurzel
unter den jeweils geprüften Gebietsbedingungen; unbekannte Operatoren,
unaufgelöste Gebiete und Ressourcenabbrüche liefern getrennte Status.
`withPreparedTrajectory(jet, forcing)` bindet die zusammengehörigen Ableitungen
und prüft die Intervallabdeckung. Das ist symbolische Ableitung einer gegebenen
Formel, keine Ableitungsschätzung aus verrauschten Messungen. Der Anfangszustand muss
mit der deklarierten Position und Geschwindigkeit am ersten Zeitpunkt
übereinstimmen. Positionen für die unabhängige Prüfung kommen aus dem
Positionsbaum. Dieselbe Anregungsformel erzeugt sowohl die inversen
Stützstellen als auch alle RK4-Anregungswerte. Eine zweite, austauschbare
Rollout-Anregung existiert in diesem Request nicht. Die älteren lokalen
Java-Callback-Verträge bleiben erhalten.

| Aussage | Bedeutung |
| --- | --- |
| `design.status == FEASIBLE` | Alle inversen Stützstellen sind innerhalb der Kontrollbox lösbar. |
| `forward.status == EVALUATED` | Die Vorwärtsauswertung wurde endlich und mit passender Kontinuität beendet. |
| `decision == ACCEPTED` | Zusätzlich liegt der gemessene RMS innerhalb der gebundenen Genauigkeitsgrenze. |

Unpassende Anfangszustände, ungenaue Trajektorien, unmögliche Bedingungen,
numerische Fehler, erschöpfte Ressourcen und Abbruch bleiben getrennte
Entscheidungen. Ein `Result` bewahrt Request, Quell- und Anregungshash,
gegebenenfalls Zeitplan und Vorwärtsergebnis, Status, Phase, Grund und Arbeit.
Bei einem Abbruch innerhalb eines Kernaufrufs fehlt dessen vollständiger
Ergebnisblock; die bis dahin angefallene Arbeit bleibt erhalten. Ein bereits
fertiger inverser Zeitplan bleibt bei fehlgeschlagener Vorwärtsprüfung sichtbar.

## Gemeinsam konstruierte Zeitpläne und unabhängige Verfeinerung

`withRateConstraints(new InverseOscillatorDesign.RateConstraints(rates, options))`
wählt die allgemeine `BoundedAffineScheduleProjection`. Sie minimiert die Summe
quadratischer skalierter Referenzabweichungen über alle Knoten unter Boxen,
Affinbedingungen und `abs(u[i+1]-u[i]) <= rate * dt`. Eine Rate null fordert
konstante Kontrollen. Dykstra-Korrekturen verbinden die Knoten. Ganze obere und untere Ketten werden
nach kumulativer Ratenverschiebung durch gewöhnliche PAVA-Projektion behandelt.
Bei kleinen Aufgaben kann nach 64 äußeren Zyklen eine einmalige begrenzte
Aktivmengenpolitur mit dem vorhandenen QR-Kern hinzukommen. Der Algorithmus
beschneidet nicht nachträglich einen punktweise berechneten Zeitplan. Bei
stückweise linearer Interpolation begrenzen diese Knotendifferenzen die
Steigung jedes offenen Teilintervalls; Ableitungen an Knicken müssen nicht
existieren. Konstruktion bleibt auf 4096 Knoten und 64 allgemeine Kontrollen
begrenzt; der Oszillatoradapter verwendet zwei Kontrollen.

Die numerische Annahme der Projektion prüft unabhängige primale Residuen in
Originaleinheiten und einen dualen Zielfunktionsabstand. Reine Änderung zwischen
Iterationen genügt ausdrücklich nicht. Grundlage sind Boyle und Dykstra (1986),
[doi:10.1007/978-1-4613-9940-7_3](https://doi.org/10.1007/978-1-4613-9940-7_3),
und die Warnung von Birgin und Raydan (2005),
[doi:10.1137/03060062X](https://doi.org/10.1137/03060062X).
Für die gewöhnliche PAVA-Projektion ist Yeganova und Wilbur (2009), Abschnitt 2,
[doi:10.1007/s10957-008-9477-0](https://doi.org/10.1007/s10957-008-9477-0), die
herangezogene Darstellung. Die Politur ist ein eigener begrenzter Vorschlag mit
höchstens 256 skalaren Kontrollkoordinaten und 128 Aktivmengenversuchen; sie
implementiert nicht den vollständigen Algorithmus von Goldfarb und Idnani
([1983](https://doi.org/10.1007/BF02591962)). Sie bleibt innerhalb der bisherigen
Arbeits- und Speichergrenzen; bei unzureichendem Speicher entfällt der Vorschlag.
Alle Vorschläge müssen denselben primal-dualen Check bestehen. Kegelkorrekturen
werden durch nichtnegative Kantenmultiplikatoren dargestellt, damit ihre
Unterstützungsfunktion tatsächlich endlich ist. Die Implementierung und ihre
numerischen Toleranzen sind eigene Anpassungen; der Abstand ist kein
intervallgesicherter Optimalitätsbeweis.
`INFEASIBLE` verlangt eine lokal unerreichbare Affinzeile. Gemeinsame
Unverträglichkeit oder fehlende Konvergenz unter dem Limit wird als
`RESOURCE_LIMIT` bewahrt, ohne globale Unmöglichkeit zu behaupten.

`withValidationRefinement(2..8)` erzeugt einen getrennten Request mit dichterem
Prüfraster und entsprechend kleinerem RK4-Schritt. Alle Arbeits-, Residual-
und Schrittzahlgrenzen bleiben erhalten. Die bestehende Obergrenze von 1024
Prüfpunkten gilt auch nach Verfeinerung; etwa 513 Punkte mal Faktor zwei werden
vor dem Start abgewiesen. Die zusätzliche Rechnung ist eine neue, explizite
Operation und trägt einen eigenen Requesthash. Der Negativtest einer zwischen
Prüfpunkten abweichenden Sinusquadrat-Trajektorie zeigt den Nutzen, aber auch
die Grenze: endliche Verfeinerung ist kein kontinuierliches Fehlerzertifikat.

## Gemeinsames Budget und reine Auswertung

Ein vorhandenes `CertificateWork`-Objekt begleitet die gesamte Operation.
Jeder Projektionsversuch, der eine Vorwärtsversuch und jeder RK4-Schritt
werden vor Ausführung jeweils als eine deklarierte Arbeitseinheit gebucht.
Beim gekoppelten Pfad zählen daneben PAVA-Einfügungen/-Zusammenlegungen,
Gram-Skalarprodukte und reservierte QR-Spaltenpaar-Operationen mit begrenzten
inneren Vektoren (höchstens 256) zu den Konstruktionsarbeitseinheiten.
Das Ergebnis weist diese drei Größen getrennt aus. Die Summe ist ein
zusätzliches gemeinsames Limit, kein Vergleich der CPU-Kosten verschiedener
Operationen. Formelbäume und Raster sind separat strukturell begrenzt;
Formelknotenoperationen und Transportaufwand werden nicht als RK4-Schritte
oder Projektionsversuche ausgegeben. `maximumTerms` prüft die vorbereiteten
skalaren Eingabefelder; es ist keine JVM-Heap-Garantie.

Die originalen Projektions-, Stichproben- und Integrationslimits bleiben
zusätzlich aktiv. Boolean-Cancellation und Thread-Interrupt werden während
Vorbereitung, Projektion, Integration und vor Annahme beobachtet; ein Interrupt
wird nicht gelöscht. Validierung startet kein frisches Budget. Erst der
ausdrücklich angeforderte unabhängige `replay` beginnt eine neue Operation mit
den ursprünglichen Limits.

`MultipleShooting.EvaluationOptions` benötigt nur Zustands-/Residualgrenzen,
Integrationsbudget, maximale Schrittweite und die Kontinuitätsbedingungen.
Der gemeinsame Solver benutzt denselben RK4- und Residualcode. Die reine
Auswertung prüft keine Jacobi-Matrixgröße; `fit` behält diese notwendige
Optimierungsgrenze. Alte `Options`-, `ForwardEvaluation`- und `Bounds`-
Signaturen bleiben erhalten. `BoundedAffineProjection.Request` verwendet
neutrale `BoxBounds`; der alte `Problem`-Typ ist ein kompatibler Adapter.

## Kanonischer Transport und Replay

`InverseControlJson.encodeRequest/decodeRequest` und
`encodeResult/decodeResult` verwenden versionierte JSON-Records und den
vorhandenen `CompiledAstReplayCodec` für Formelbäume einschließlich der
Binary64-Literalbits. Es werden keine Callbacks oder Klassenkennungen
deserialisiert. Unbekannte Felder, doppelte Schlüssel, Skalar-Coercions,
unpassende Versionen und alternative kanonische Schreibweisen werden
abgewiesen. Der Transport ist auf 4 MiB Zeichen begrenzt; der vorhandene CLI
begrenzt Seeddateien zusätzlich auf 1 MiB Bytes.

Modellkennung, Paper-Version, Annahmen, Zeitraster, ursprüngliche Limits,
Kontrollbox, optionale Änderungsraten samt Projektionsgrenzen und Annahmeschwelle gehören zur Requestidentität. Resultate
speichern diesen Request samt Hash und Anregungshash. Eine Änderung von
Kontrollbox, Anregung oder RMS-Schwelle passt daher nicht mehr zu demselben
Beleg. Das vollständige Resultat einschließlich Zeitplan, Fehlern und Arbeit
ist kanonisch transportierbar.

Decodieren überprüft Struktur und Bindungen; es führt keine numerische
Verifikation durch. `InverseControlDiscovery.replay(expectedRequest, result)`
vergleicht zunächst die Requestidentität und rekonstruiert anschließend den
gesamten Ablauf. Ein manipuliertes Genauigkeitsergebnis fällt beim Vergleich
mit der unabhängig ausgeführten kanonischen Evidenz auf. Exakte Gleichheit
des Replays ist für denselben deterministischen Zahlenpfad gedacht; ein
Timeout oder Abbruch kann bei einer Wiederholung an anderer Stelle eintreten.

Die ergänzten Felder und Modellannahmen verwenden Request-, Ergebnis- und
Domainversion **v2**. V1-JSON wird ausdrücklich abgewiesen; Clients müssen einen
V2-Request mit dem aktuellen Encoder erzeugen und das Ergebnis neu prüfen.
Der bisherige Java-Requestkonstruktor ohne Änderungsraten bleibt erhalten und
wählt weiterhin die unabhängige punktweise Konstruktion.

## SDK, Domain, CLI und Workbench

Direktaufruf ohne SDK:

```java
var result = InverseControlDiscovery.execute(request);
var replay = InverseControlDiscovery.replay(request, result);
```

Der dünne SDK-Einstieg lautet
`DynamicsDiscovery.designAndValidateOscillator(request)` beziehungsweise
die Überladung mit `BooleanSupplier` für Abbruch. Die stabile SDK-API und
die empirische Reife einer Strategie sind verschiedene Eigenschaften:
Der Java-Einstieg bleibt kompatibel, die Strategie bleibt eine ausdrücklich
gewählte Fähigkeit ohne allgemeinen Genauigkeits- oder Geschwindigkeitsanspruch.

`InverseControlDomainProvider` ist als Service registriert. Die Domain
`inverse-control@v2` erzeugt einen wartenden Requestzustand und führt genau
einen begrenzten Konstruktions-/Validierungsübergang aus. Ein Graphbudget ohne
Übergang führt keine numerische Arbeit aus. Wiederbesuche desselben Zustands
und die Kandidatenwertung verwenden dessen fertiges Ergebnis weiter.

Der vorhandene CLI verwendet eine explizit gewählte Providerklasse:

```sh
java -cp "$CP" de.regelsuche.sdk.discovery.cli.DiscoveryCli \
  list de.regelsuche.sdk.discovery.InverseControlDomainProvider
java -cp "$CP" de.regelsuche.sdk.discovery.cli.DiscoveryCli \
  run de.regelsuche.sdk.discovery.InverseControlDomainProvider \
  inverse-control@v2 control-run request.json evidence.json
```

`request.json` entsteht aus `InverseControlJson.encodeRequest(request)` oder
dem typisierten `InverseControlDomainProvider.inputCodec()`. Die Workbench
benutzt dieselbe Domain-Komposition. Ihr Host muss den Provider mit
`-Dregelsuche.discovery.providers=de.regelsuche.sdk.discovery.InverseControlDomainProvider`
freigeben; der HTTP-Aufruf kann keine Providerklasse aktivieren.

Die generische Domain bestätigt nur akzeptierte numerische Resultate und
kennzeichnet deren Zertifikatsart als `finite-grid-control-acceptance`.
Genauigkeitsablehnung, Anfangszustandskonflikt und punktweise Unmöglichkeit
erscheinen als `REFUTED`; Ressourcen-, numerische und Abbruchzustände als
`INCONCLUSIVE`. In allen ausgeführten Fällen bleibt der vollständige
`workflowResult` im Domainpayload, auch ohne ausgewählten Kandidaten oder
Zertifikat. Diese grobe Plattformzuordnung ersetzt die genaue
`workflowStatus`-/`designStatus`-/`forwardStatus`-Unterscheidung nicht.

## Belege und Folgerung

Die neuen gezielten Tests prüfen einen nichtkonstanten Zielverlauf auf 513
Punkten, die zulässige aber ungenaue Ableitungsgegenkontrolle, falschen
Anfangszustand, ausgetauschte Anregungsidentität, unerreichbare Kontrollen,
einen erst im Rollout sichtbaren Anregungspol, gemeinsame Budgeterschöpfung,
Abbruch und kanonischen Replay einschließlich manipuliertem RMS. Domain- und
CLI-Prüfungen laufen über den echten ServiceLoader-Katalog und erhalten die
vollständigen Fehlerstatus. Eine reine Auswertung mit 512 Variablen und
19.200 Residuen besteht, obwohl die unbenutzte Jacobi-Matrix das alte
Speicherlimit überschreiten würde; Optimierung bleibt dafür begrenzt.

```sh
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=InverseControlDiscoveryTest,InverseControlPlatformTest,BoundedAffineProjectionContractTest,MultipleShootingPureEvaluationTest,BoundedAffineProjectionTest,InverseOscillatorDesignTest,InverseOscillatorDiscoveryTest,MultipleShootingEvaluationTest,MultipleShootingTest,DynamicsDiscoveryTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Diese Befunde qualifizieren Ablauf, Bindung und Negativentscheidungen. Die
[historischen sechs Vergleichspaare](RESULTS.md), ihr Informationsvorteil
durch gegebene Ableitungen und die Grenze des gezählten Vorwärtsaufwands
bleiben unverändert. Die neuen allgemeinen Zeitplanprüfungen vergleichen
kleine quadratische Programme unabhängig mit aktiver Mengenaufzählung und
prüfen Skalierung, Ressourcenstatus, Abbruch, Transport und echte Katalognutzung.
Symbolische Ableitungen werden gegen unabhängige analytische Ausdrücke geprüft.
Kontinuierliche Fehlerzertifikate, belastbare Ableitungsschätzung aus Rauschen,
robuste Regelung und globale Stabilität sind weiterhin offene Anforderungen.
Das [getrennt eingefrorene Robustheitspanel](../inverse-slew-20261212/README.md)
bewahrt zwei anfänglich negative Versionen und ihre Quellsnapshots. Die aktuelle
achtteilige analytische Bestätigung erreicht sechs ratenzulässige und genaue
Zeitpläne gegenüber null beim unabhängigen Basispfad. Dafür steigt der deklarierte
Konstruktionsaufwand stark. Zwei Ressourcenlimits, durchgehend negative
Rauschfälle, Forcing-Mismatch und der ungelöste variable akustisch skalierte
Simulationsfall bleiben sichtbar; daraus folgt kein allgemeiner Laufzeitgewinn.

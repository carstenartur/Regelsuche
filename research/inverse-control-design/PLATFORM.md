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
- die ursprünglichen `InverseOscillatorDesign.Options`;
- unabhängige Validierungszeiten, `MultipleShooting.EvaluationOptions`,
  gemeinsame `IterationLimits` und einen expliziten maximalen Positions-RMS.

Die Validierung deckt dasselbe geschlossene Zeitintervall ab und enthält
mindestens einen inneren Zeitpunkt außerhalb des Konstruktionsrasters.
Die API erlaubt höchstens 16.384 Konstruktionspunkte und 1.024
Validierungspunkte. Die tatsächlichen Limits im Request können enger sein.
Der 513-Punkte-Test ist eine dichte Prüfung des konkreten Testfalls; die API
behauptet nicht, dass jede zulässige Rasterwahl ausreichend dicht ist.

Die Zielableitungen werden ausdrücklich geliefert. Der Anfangszustand muss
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

## Gemeinsames Budget und reine Auswertung

Ein vorhandenes `CertificateWork`-Objekt begleitet die gesamte Operation.
Jeder Projektionsversuch, der eine Vorwärtsversuch und jeder RK4-Schritt
werden vor Ausführung jeweils als eine deklarierte Arbeitseinheit gebucht.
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
Kontrollbox und Annahmeschwelle gehören zur Requestidentität. Resultate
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
Signaturen bleiben kompatibel, die Strategie bleibt eine ausdrücklich
gewählte Fähigkeit ohne allgemeinen Genauigkeits- oder Geschwindigkeitsanspruch.

`InverseControlDomainProvider` ist als Service registriert. Die Domain
`inverse-control@v1` erzeugt einen wartenden Requestzustand und führt genau
einen begrenzten Konstruktions-/Validierungsübergang aus. Ein Graphbudget ohne
Übergang führt keine numerische Arbeit aus. Wiederbesuche desselben Zustands
und die Kandidatenwertung verwenden dessen fertiges Ergebnis weiter.

Der vorhandene CLI verwendet eine explizit gewählte Providerklasse:

```sh
java -cp "$CP" de.regelsuche.sdk.discovery.cli.DiscoveryCli \
  list de.regelsuche.sdk.discovery.InverseControlDomainProvider
java -cp "$CP" de.regelsuche.sdk.discovery.cli.DiscoveryCli \
  run de.regelsuche.sdk.discovery.InverseControlDomainProvider \
  inverse-control@v1 control-run request.json evidence.json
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
bleiben unverändert. Kontinuierliche Fehlerzertifikate, Ableitungsschätzung
aus Rauschen, zeitliche Kontrollableitungsgrenzen, robuste Regelung und
globale Stabilität sind weiterhin offene Anforderungen.

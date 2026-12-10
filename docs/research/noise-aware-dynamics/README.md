# Rauschbewusste Dynamik und Anpassung von Zuständen

Stand: 10. Dezember 2026. **Experimenteller Opt-in-Kern.** Die vollständige
Kombination verbessert neun von zwölf konstruierten Fällen gegenüber dem
schwachen OLS-Vergleich und verschlechtert einen. Die aufsummierte gemessene
Zeit steigt von 0,057 auf 50,624 Sekunden. Spektrale Fenster allein verlieren
fünf Paarungen. Diese Ergebnisse rechtfertigen keinen Wechsel der Defaults.

Der unveränderte bisherige Geschwindigkeitsfit, seine öffentlichen
Konstruktoren und `WeakPositionBalance` bleiben erhalten. Der frühere
[öffentliche Vergleich](../integral-particle-dynamics/public-v2.md) mit W8
1/6 gegenüber V2 und V8 je 2/6 wird durch diesen synthetischen Versuch nicht
ersetzt. Ein neuer öffentlicher Wettbewerbsdurchlauf ist **NOT_EVALUATED**.

Das unabhängige Review deckte anschließend zwei nicht vom Panel erfasste
Vertragsfehler auf. Die [lokalisierten Korrekturen](#reviewkorrekturen-und-getrennte-nachprüfung)
bestehen mit 41 Tests; der einmalige erneute 108-Zeilen-Lauf ändert kein
ausgegebenes Nicht-Zeit-Feld. Die ursprünglichen Messungen bleiben erhalten.

## Fähigkeiten und Informationsgrenze

`WeakErrorsInVariables` stellt lineare schwache Gleichungen und ihre
Ableitungen nach denselben beobachteten Skalaren dar. Für den Residualvektor
`r(beta) = target - design*beta` wird die erste Ordnung der Kovarianz
berechnet:

```text
J[r,k](beta) = d(target[r])/dx[k] - sum_c beta[c] * d(design[r,c])/dx[k]
C(beta) = J(beta) * diag(observationVariance) * transpose(J(beta))
```

Damit tritt Positionsrauschen auf beiden Seiten der Gleichung auf. Zwei
überlappende Fenster teilen dieselben Messindizes und erhalten im Allgemeinen
nicht verschwindende Nebendiagonalen. Unabhängige Bahnen besitzen disjunkte
Messindizes. Die Implementierung verwendet die vollständige Zeilenkovarianz;
sie ersetzt diese nicht durch Hubergewichte oder eine diagonale Näherung.

Der Fitter startet mit dem vorhandenen rangprüfenden QR-Löser. Anschließend
aktualisiert er `C(beta)`, führt eine Cholesky-Zerlegung aus und löst das
weiß gemachte Gleichungssystem erneut mit demselben QR-Löser. Es wird keine
explizite Inverse gebildet. Die relative diagonale Regularisierung ist eine
sichtbare Option. Bei vollständig rauschfreien Beobachtungen wird OLS direkt
zurückgegeben; Rangmangel, nicht darstellbare Kovarianzen und erschöpfte
Grenzen besitzen getrennte Statuswerte. Die Diagnostik nennt die zuletzt zum
Lösen verwendete Kovarianzregularisierung und größte Zeilenkorrelation sowie
Iterationszahl, Koeffizientenänderung und Ableitungsspeicher.

`WeakTestFunctions` ergänzt den bisherigen kompakten Polynomansatz um
Sinus- und Kosinusmodulationen mit höchstens 16 Perioden je Fenster. Die
Zeiten dürfen ungleichmäßig sein. Der diskrete Zielmoment annihiliert affine
Positionsverläufe; die Kraftseite verwendet vorzeichenbehaftete
Trapezgewichte. Die Normierung mit der absoluten Fläche vermeidet die Division
durch ein nahezu verschwindendes vorzeichenbehaftetes Integral. Ein zu grobes
Raster wird abgelehnt. Dies ist ein fester begrenzter Funktionskatalog,
keine automatische Multitaper-Spektralschätzung.

`NoiseAwareParticleDynamics` verwendet die vorhandenen radialen Kraftmerkmale
und ihre analytischen Ableitungen nach allen wechselwirkenden Positionen.
Zusätzliche dünn besetzte Quellenmengen werden deterministisch nach Größe
und Index aufgezählt. Gemeinsame Quellen und die volle individuelle
Quellenmenge bleiben konkurrierende Modelle. Die angepassten Koeffizienten
und die stationären Hypothesen entstehen ausschließlich aus den
Anpassungsbahnen. Eine separate Liste von Auswahlbahnen bewertet anschließend
schwache Bilanzen oder vollständige Rollouts ohne Zwischenkorrektur auf die
Messwerte. Die schwache Auswahl bewertet sämtliche Teilchen, einschließlich
der Nullbeschleunigung fester Hypothesen. Deren konstante Position wird
zusätzlich durch einen an der deklarierten Positionsrauschstärke skalierten
Fehler bewertet; dadurch kann auch gleichförmige Drift widersprechen.
Die Auswahl löst keinen erneuten Fit aus.

`MultipleShooting` kann unabhängig von Partikeln und Studienfamilien verwendet
werden. Ein deterministischer Zustandsraumvertrag liefert Ableitungen und
beobachtete Ausgaben. Mehrere unabhängige Serien teilen Parameter; bekannte
Massendaten oder Eingänge können über den Serienindex berücksichtigt werden.
Jedes Segment besitzt einen expliziten Anfangszustand einschließlich nicht
beobachteter Zustandskoordinaten. Ein gedämpfter Gauss-Newton-Schritt mit
begrenzten Differenzenquotienten optimiert Parameter und Segmentzustände
innerhalb endlicher Boxgrenzen. RK4 integriert die Segmente. Der Endzustand
eines Segments muss innerhalb einer ausdrücklichen Toleranz zum folgenden
Anfangszustand passen. Zurückgegebene Ableitungen werden nach der
Dimensions- und Endlichkeitsprüfung kopiert; Modelle dürfen deshalb ihren
eigenen Ausgabepuffer wiederverwenden. Eine Verletzung der Kontinuität erhält den Status
`CONTINUITY_NOT_SATISFIED`, auch bei kleinen Beobachtungsfehlern.

Eine optionale Partikelanpassung ruft genau diesen Baustein vor der
Auswahlbewertung auf. Nur ein konvergierter Schießfit mit ausreichender
Kontinuität ersetzt die vorherigen Koeffizienten. Ein fehlgeschlagener
Schießfit bleibt im Kandidatenergebnis sichtbar und erhält den vorigen Fit.
`COMPLETE` im Suchergebnis bedeutet vollständige Bearbeitung des angebotenen
Katalogs; die getrennten Regressions- und Schießstatuswerte geben an, ob die
jeweilige numerische Iteration konvergiert ist.

## Öffentlicher Aufruf

Der neue SDK-Einstieg delegiert ohne eigene Mathematik:

```java
var structure = new ParticleDynamics.Options(
        new double[] {-1, 1}, new double[] {.1}, 16, 64, .02,
        true, false, true);
var options = NoiseAwareParticleDynamics.Options.defaults(structure, .01)
        .withSpectral(1)
        .withSparseSources(1, 4);
var result = DynamicsDiscovery.fitParticles(fittingTrajectories,
        selectionTrajectories, options);
```

`DynamicsDiscovery.fitWeakEquations` macht den Kovarianzvertrag auch ohne
Partikelmodell zugänglich. `fitStateSpace` verwendet ein frei angegebenes
`MultipleShooting.Model` und explizite Segmente und Boxgrenzen.
`selectRollouts` bewertet bereits angepasste Gesetze. Der mathematische
Partikeleinstieg ist zusätzlich als neue Überladung von
`ParticleDynamics.fit(fitting, selection, options)` verfügbar.
Die [SDK-Tests](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DynamicsDiscoveryTest.java)
zeigen ausführbare Aufrufe aller vier Wege.

## Vorab festgelegte Paarungen und Ergebnisse

Das [Protokoll](protocol.md) wurde in `854cf17f8` vor dem ersten Lauf
festgeschrieben. Implementierung und Generatoren des ersten Laufs sind
`7ac11c868`. Je drei Familien, zwei Seeds und zwei Rauschstufen ergeben zwölf
Fälle. Zwei Anpassungsbahnen und eine Auswahlbahn enthalten jeweils 49
Beobachtungen. Eine weitere rauschfreie Bahn mit 97 Zeitpunkten dient nur der
externen Auswertung. Der Verlauf wird von einem einzigen Anfangszustand aus
vorhergesagt. Die Wahrheitsgeneratoren verwenden analytische Lösungen oder
einen bereits vorhandenen unabhängigen RK4-Integrator.

Die Positionsstandardabweichung ist 0 beziehungsweise 0,01, die
Geschwindigkeitsstandardabweichung das Fünffache. Der Kovarianzfit kennt die
im Versuch vorgegebene Rauschstärke. Alle Arme sehen dieselben jeweiligen
Messbänder; die externe Wahrheit bleibt ausgeschlossen. Der historische
Geschwindigkeitsarm verwendet ebenfalls 16 Intervalle und seine bestehende
interne Trajektorienvalidierung. Er ist keine Messung der unveränderten
Defaultkonfiguration mit zwei Intervallen.

Die [108 Einzelzeilen](results-v1/paired-results.tsv) und die
[Zusammenfassung](results-v1/summary.json) enthalten sämtliche Resultate.
Alle 108 externen Prognosen sind endlich. Die Tabelle vergleicht jedes
Verfahren paarweise mit `weak_ols`. Für Gleichstände gilt
`abs(a-b) <= max(1e-14, 1e-6*max(a,b))`.

| Arm | Gewinne | Gleichstände | Verluste | Median externer normierter MSE | Zeit aller zwölf Fälle, s |
| --- | ---: | ---: | ---: | ---: | ---: |
| Geschwindigkeitsreferenz | 4 | 2 | 6 | 1,20778 × 10⁻⁸ | 0,045 |
| Schwache OLS-Basis | 0 | 12 | 0 | 1,68647 × 10⁻⁵ | 0,057 |
| Kovarianz allein | 4 | 6 | 2 | 1,02055 × 10⁻⁶ | 0,235 |
| Spektrale Funktionen allein | 1 | 6 | 5 | 2,65914 × 10⁻⁵ | 0,099 |
| Sparse Quellen allein | 2 | 9 | 1 | 3,19326 × 10⁻⁶ | 0,113 |
| Rolloutauswahl allein | 1 | 10 | 1 | 1,68647 × 10⁻⁵ | 0,086 |
| Mehrfachschießen allein | 10 | 2 | 0 | 4,96700 × 10⁻⁷ | 17,852 |
| Kombination ohne Schießfit | 4 | 6 | 2 | 9,42401 × 10⁻⁷ | 4,136 |
| Vollständige Kombination | 9 | 2 | 1 | 4,96668 × 10⁻⁷ | 50,624 |

Die ursprüngliche Geschwindigkeitsreferenz besitzt den kleinsten Median
über diesen gemischten Bestand. Paarweise Gewinne gegenüber einer schwachen
Basis sind daher kein allgemeiner Überlegenheitsnachweis gegenüber dem
bestehenden Verfahren. Die Mediane mischen rauschfreie und verrauschte Fälle;
für die Entscheidung sind die Einzelpaare und die Verluste maßgeblich.

Die spektrale Variante allein erhöht beispielsweise im sparsamen Quellenfall
mit Seed 20261220 und Rauschen 0,01 den Fehler von `8,43079e-5` auf
`0,0302756`. Die vollständige Kombination verliert beim nichtlinearen
Massenfall mit Seed 20261221: `1,53459e-4` statt `1,11556e-4`. Beide
Kovarianzvarianten ohne Schießfit verlieren zwei verrauschte Paarungen.

Der Schießarm führt 2.745.856 RK4-Schritte aus, die volle Kombination
7.323.744. 62 beziehungsweise 184 lokale Kandidatenverfeinerungen erfüllen
ihren Konvergenz-/Kontinuitätsvertrag nicht und behalten den ursprünglichen
Fit; diese Fälle wurden nicht aus der Kostenmessung entfernt. Die
Rolloutauswahl benötigt 27.200 Schritte allein und 75.168 in jeder
Kombination. Die gemessenen Wandzeiten enthalten Anpassung, Auswahl und
externe Prognose, einschließlich verworfener Kandidaten. Sie stammen aus
einem lokalen JVM-Lauf unter Java 25, Maven 3.9.16, 512 MiB Heap und möglichen
parallelen Arbeiten. Sie sind kein isolierter Geschwindigkeitsbenchmark.

## Grenzen und begründete Folgerung

- Die Kovarianz verwendet unabhängige skalare Messfehler mit vorgegebenen
  Varianzen. Gemeinsame schwache Zeilen sind korreliert; zeitlich farbiges
  Sensorrauschen oder unsichere Massen sind dagegen kein implementierter
  Beobachtungsfehlervertrag. Die linearisierte Kraftunsicherheit beseitigt
  weder Rauscheinfluss höherer Ordnung noch Quadraturfehler.
- Die GLS-Iteration ist kein vollständiger nichtlinearer Maximum-Likelihood-
  Fit und liefert keine zertifizierten Konfidenzintervalle. Bei starkem
  Rauschen und nichtlinearen Kräften kann sie schlechter als OLS sein.
- Der feste Spektralkatalog enthält keine datenadaptive Multitaperauswahl.
  Seine zusätzliche Rauschverstärkung kann ohne angemessene Kovarianzbehandlung
  erheblich schaden; die fünf Verluste machen das im vorliegenden Panel sichtbar.
- Quellenindizes hängen von der beobachteten Teilchenreihenfolge ab. Ein
  abgeschnittener Trägerkatalog meldet seine Grenze; er beweist nicht, dass
  keine bessere Quellenmenge existiert. Die bestehende strenge Erkennung
  unbewegter Teilchen bleibt eine zusätzliche eingeschränkte Hypothese.
- Standardmäßig sind höchstens 256 Kovarianzzeilen und zwei Millionen
  Ableitungseinträge erlaubt; die harten Obergrenzen sind 512 Zeilen und acht
  Millionen Einträge. Größere öffentliche Messbänder benötigen einen eigens
  festgelegten Fenster-/Funktionsetat. Der neue Pfad wurde hier nicht auf
  den früheren öffentlichen Aufgaben bewertet.
- Mehrfachschießen ist eine lokale numerische Anpassung. Endliche
  Parameter-/Zustandsgrenzen, Integrationsschritte, Iterationen, Auswertungen
  und Matrixgrößen werden geprüft und im Ergebnis beibehalten. Eine kleine
  Segmentdiskontinuität ist eine Toleranzprüfung, kein Existenz- oder
  Eindeutigkeitsbeweis für das dynamische Gesetz.

Die Bausteine erweitern den wiederverwendbaren mathematischen und
öffentlichen SDK-Vertrag. Der nächste belastbare Leistungsnachweis benötigt
unabhängige Familien, unbekannte beziehungsweise geschätzte Sensorvarianzen
und einen vorab festgelegten öffentlichen Kostenvergleich. Die bisherigen
Defaults bleiben bestehen.

## Qualifikation und Reproduktion

Die Tests prüfen unter anderem die analytische volle GLS-Lösung im Vergleich
zu diagonalen Gewichten, parameterabhängige Neugewichtung, Nullrauschen,
singuläre Kovarianz, Rangmangel, numerischen Überlauf, analytische
Kraftableitungen, affine Nullmomente auf ungleichmäßigen Rastern, sparse
Quellen, unabhängige Auswahlparameter, Rolloutgrenzen, unbeobachtete
Geschwindigkeiten, Kontinuität, Abbruch und den vollständigen kombinierten
Aufruf. Die bestehenden neun Partikeltests, fünf schwachen Bilanztests und
der bisherige SDK-Test werden mitgeprüft. Produktion und Tests des neuen
Codes werden mit `-Xlint:all -Werror` kompiliert.

Der erste abschließende Offline-Maven-Lauf auf `d86a7cac0`, vor dem unabhängigen
Review, bestand mit **37 Tests**:
34 mathematischen Prüfungen einschließlich des Studienlaufs und drei
SDK-Prüfungen. Nach der Methodenzerlegung sind sämtliche 108 Zeilen in allen
15 Feldern außer der Wandzeit exakt gleich. Das unveränderte native
Hotspotgate besteht ohne Ausnahme oder Verletzung. Die neuen Methoden für
Katalogaufbau, Schießvorbereitung, Zeilenaufbau und Kovarianz sinken bei der
kognitiven Komplexität von 44/39/34/35 auf 7/5/11/5.

```bash
mvn -B -o -P!product-reactor -pl regelsuche-discovery-sdk -am \
  -Dtest=WeakErrorsInVariablesTest,WeakTestFunctionsTest,MultipleShootingTest,NoiseAwareParticleDynamicsTest,DynamicsDiscoveryTest,ParticleDynamicsTest,WeakPositionBalanceTest,ParticleDynamicsDiscoveryTest,NoiseAwareDynamicsStudyTest \
  -Ddynamics.study=true \
  -Ddynamics.study.output=/tmp/noise-aware-dynamics-reproduction \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Der lokale Abhängigkeitscache muss die unveränderten Projektversionen
enthalten. Ein normaler Testlauf ohne `dynamics.study=true` überspringt nur
den Studienlauf. Der [Qualifikationsnachweis](results-v1/qualification.json)
enthält den abschließenden Teststand, das unveränderte Hotspotgate und den
exakten Replayvergleich nach der Methodenzerlegung. Die Qualitätsarbeit
ändert keine Grenzwerte oder Ausnahmen und ersetzt keine historischen
Messwerte.

## Reviewkorrekturen und getrennte Nachprüfung

Das unabhängige Review von `6d09952b3` identifizierte zwei wichtige
Korrektheitsfehler. Bei einem legal wiederverwendeten Callback-Ausgabepuffer
überschrieb `MultipleShooting` frühere RK4-Stufen. Die Probe `x'=x`, `x(0)=1`
mit einem Einzelschritt der Länge 1 ergab `3,75` statt `65/24`. Commit
`f77c73d24` übernimmt deshalb die validierten Ableitungswerte durch eine Kopie.
Frische Arrays und wiederverwendete Puffer ergeben nun denselben bekannten
RK4-Wert und denselben konvergierten Fit.

Außerdem ließ die schwache Auswahl die Gleichungen als fest angenommener
Teilchen aus. Ein im Training stationärer Anker konnte sich daher auf der
separaten Auswahlbahn beschleunigen, ohne seinen behaupteten Stillstand im
Score zu widerlegen. Commit `9daa6de30` verwendet für die Auswahl alle
Teilchen und für feste Hypothesen tatsächlich null Kraftmerkmale. Die
gemeinsame Zielnorm enthält damit unabhängig vom Kandidaten dieselben
beobachteten Gleichungen. Der Reviewfall hatte zuvor den Fehler
`7,452356835595739e-7`; sein vollständiger schwacher Anteil beträgt
`0,7488786369504499`.

Nullbeschleunigung allein erlaubt weiterhin eine affine Positionsdrift.
Für feste Hypothesen kommt deshalb der quadratische Überschreitungsfehler
gegenüber der Anfangsposition hinzu. Pro Auswahlbahn wird wie bei der
Rolloutbewertung mit `s=max(1,max(abs(position)))` skaliert. Der zusätzliche
Residual ist

```text
max(0, abs(x_k/s - x_0/s) - 3*sqrt(2)*sigma/s
       - 8*ulp(max(abs(x_k/s), abs(x_0/s))))
```

Der Nenner umfasst alle zukünftigen Zeit-/Teilchen-/Koordinatenpositionen,
auch die mobilen, und ist damit unabhängig von der festen Teilmenge.
Anschließend werden die Bahnfehler gemittelt. Die Reserve nutzt die
Differenzvarianz `2*sigma^2` zweier unabhängiger Positionsmessungen und eine
Rundungsreserve. Der Faktor 3 ist eine offengelegte weiche Bewertungsheuristik,
kein simultaner Konfidenztest. Bewegung innerhalb der Reserve muss nicht
unterscheidbar sein; eine harte Stationaritätsentscheidung wird nicht behauptet.
Die Option bleibt `WEAK_BALANCE`, und Auswahlwerte verändern weder
Quellenmengen noch angepasste Parameter.

Vier neue Regressionen wurden vor den zugehörigen Produktionskorrekturen
rot ausgeführt. Sie prüfen den wiederverwendeten Puffer, den beschleunigten
Anker, einen Anker mit konstanter Geschwindigkeit und die Rauschkontrolle
mit alternierenden Positionen von ±0,01 bei `sigma=0,01`. Letztere erzeugt
keinen zusätzlichen Stationaritätsfehler gegenüber demselben mobilen
Beschleunigungsmodell; beide sehen dennoch sämtliche schwachen Gleichungen.
Alle **15 fokussierten Tests** und anschließend **41 Tests** im bestehenden
strikten Offline-SDK-Reactor bestehen: 38 mathematische Prüfungen einschließlich
des Studienlaufs und drei SDK-Prüfungen, ohne Fehler oder übersprungene Tests.

Genau ein neuer vollständiger Lauf auf `9daa6de30` liefert **108/108 endliche
Prognosen und null Änderungen in allen 15 ausgegebenen Nicht-Zeit-Feldern**
gegenüber dem ersten Lauf. Diese Aussage bezieht sich auf die Präzision der
TSV-Ausgabe. Das Panel enthielt keine wiederverwendeten Ableitungspuffer und
keinen im Training festen, auf der Auswahlbahn bewegten Anker; sein identischer
Replay ersetzt daher die neuen negativen Kontrollen nicht. Gewinne, Verluste,
Koeffizienten, Status und Arbeitszähler bleiben unverändert. Die separaten
Wandzeiten betragen nun aufsummiert 0,057 Sekunden für schwaches OLS und
50,972 Sekunden für die volle Kombination; parallele lokale Arbeiten erlauben
keine isolierte Geschwindigkeitsfolgerung aus der Zeitdifferenz.

Die [neue Qualifikation](results-review-v2/qualification.json), der
[exakte Vergleich](results-review-v2/replay-comparison.json), die
[neuen Rohwerte](results-review-v2/replay-results.tsv), die
[vollständige Maven-Ausgabe](results-review-v2/maven-qualification.txt) und
das [unveränderte Komplexitätsgate](results-review-v2/complexity-gate.json)
sind getrennt gespeichert. Das Gate besteht erneut mit 17 Hotspots und
null Verletzungen. `results-v1` bleibt vollständig unverändert.

Nach Übernahme von Hauptbranch `7f5020e3a` sind auch die vier zentralen
`RegelsucheDiscovery`-Delegates im eigenständigen Branch enthalten. Sie
verwenden weiter `DynamicsDiscovery` und den gemeinsam geprüften Kern.
Die zwei Fassaden werden ausdrücklich mit `-Xlint:all -Werror` kompiliert.
Ein zusätzlicher günstiger Offline-Lauf besteht mit drei SDK-Tests, die
alle vier zentralen Aufrufe und den bisherigen Partikelaufruf abdecken.
Die numerischen Quellen und Tests sind gegenüber dem vollständigen
Replaystand `9daa6de30` unverändert. [Zentrale SDK-Qualifikation und exakter
Aufruf](results-review-v2/central-sdk-qualification.json)

## Primärquellen und Umfang der Umsetzung

1. [Direct Estimation of Parameters in ODE Models Using WENDy](https://link.springer.com/article/10.1007/s11538-023-01208-6),
   2023: Motivation für die parameterabhängige Fehler-in-Variablen-Kovarianz,
   iterative GLS-Anpassung und Cholesky-Behandlung. Hier umgesetzt ist eine
   begrenzte Variante für diskrete schwache Beschleunigungsbilanzen.
2. [WENDy for Nonlinear-in-Parameters ODEs](https://arxiv.org/abs/2502.08881),
   2025: weiterführende nichtlineare Likelihood-Anpassung. Der neue Kern
   beansprucht keine Portierung dieses MLE-Verfahrens oder seiner
   multiplikativen Rauschmodelle.
3. [Fourier Weak SINDy](https://proceedings.mlr.press/v331/chen26b.html), 2026:
   Motivation für spektrale schwache Funktionen. Die publizierte adaptive
   Multitaperauswahl ist hier nicht umgesetzt.
4. [A guided residual search for nonlinear state-space identification](https://arxiv.org/abs/2602.22964),
   2026: Motivation für die anschließende Anpassung von Parametern und
   Zuständen durch Mehrfachschießen. Der allgemeine Segmentvertrag ist
   umgesetzt; die publizierte vollständige GRS-Pipeline wird nicht behauptet.


### Central SDK entry point

The same reusable implementations are also reachable through `RegelsucheDiscovery.fitNoiseAwareParticles`, `fitWeakEquations`, `fitStateSpace` and `selectParticleRollouts`. These delegate to `DynamicsDiscovery`; mathematical implementations remain in the shared mathematical module. The SDK integration tests exercise this central path.

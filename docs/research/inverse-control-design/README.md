# Beschränkte inverse Steuerung zeitabhängiger Systeme

## Zweck und mathematischer Vertrag

Ein vorgegebener Verlauf kann die Suche nach zeitabhängigen Systemparametern
auf eine affine Bedingung je Zeitpunkt reduzieren. Für einen fremderregten
Oszillator lautet sie

\[
\gamma(t)x'(t)+k(t)x(t)=f(t)-x''(t),\qquad k(t)=\omega_0(t)^2.
\]

`InverseOscillatorDesign` verwendet dafür den allgemeinen Kern
`BoundedAffineProjection`. Dieser löst bei endlichen Boxgrenzen

\[
\min_{\ell\le u\le h}\sum_i((u_i-r_i)/s_i)^2
\quad\text{mit}\quad a^Tu=b,\;s_i>0.
\]

Die positiven Skalen sind explizite Eingaben. Damit können etwa Dämpfung und
quadratische Kreisfrequenz in ihren jeweiligen Einheiten gewichtet werden.
Der Referenzpunkt muss innerhalb der Box liegen. Der allgemeine Baustein
unterstützt bis zu 64 Kontrollgrößen und ist unabhängig vom Oszillatormodell.

Die Konstruktion überträgt die inverse affine Bedingung und die skalierte
Referenzabweichung aus Erica Paul, Wai Chun Wong, Gregory J. Chaplain,
Jensen Li und Simon A. R. Horsley, *Inverse-designed acoustic scattering
through time-varying oscillator dynamics*, arXiv:2612.12898v1, eingereicht am
8. Dezember 2026, insbesondere Gleichungen (9), (10) und (14).
[Originalveröffentlichung, festgelegte Version 1](https://arxiv.org/abs/2612.12898v1)
und [Volltext](https://arxiv.org/html/2612.12898v1).
Das hier implementierte Modell hat eine ausdrücklich gelieferte Anregung;
akustische Rückkopplung, räumliche Übertragungsfunktionen und Verzögerungen
gehören nicht zu diesem Modellvertrag.

## Umsetzung und Wiederverwendung

Die Mathematik liegt vollständig in `regelsuche-math-algorithms`:

- `BoundedAffineProjection` prüft das erreichbare Intervall und löst die
  gewichtete Boxprojektion durch eine monotone, begrenzte duale Suche. Das
  Ergebnis wird in den ursprünglichen Einheiten erneut gegen die affine
  Gleichung geprüft. Restfehler und zulässige Restfehlertoleranz werden mitgeliefert.
- `BoundedAffineScheduleProjection` koppelt auf ausdrücklichen Wunsch alle
  Knoten durch physikalische Änderungsraten. Die Dykstra-Projektion auf Boxen,
  affine Zeilen und vollständige obere/untere Differenzketten prüft primale
  Zulässigkeit und einen numerischen dualen Abstand. Eine kleine begrenzte
  Aktivmengenpolitur verwendet den vorhandenen QR-Kern. Der Oszillatoradapter
  ist `designWithRates`.
- `ScientificDerivatives` verwendet den vorhandenen Kerndifferenzierer für
  einen gemeinsamen portablen Positionsbaum und seine ersten zwei Ableitungen.
  Gebiets-, Arbeits- und Speichergrenzen bleiben explizit.
- `InverseOscillatorDesign` bildet die Kontrollgleichungen aus expliziten
  Stichproben von Zeit, Position, Geschwindigkeit, Beschleunigung und Anregung.
  Dämpfung und Steifigkeit dürfen jeweils veränderlich oder durch gleiche
  Unter-/Obergrenzen festgelegt sein.
- Ein vollständiger `Schedule` wird nur ausgegeben, wenn alle Stichproben
  erfolgreich sind. Die lineare Interpolation bleibt einschließlich
  Rundungsfällen innerhalb der konstanten Kontrollbox. `at` extrapoliert nicht.
- `Schedule.model` stellt einen Adapter für `MultipleShooting.Model` bereit.
  Die neue Methode `MultipleShooting.evaluate` verwendet den bereits bestehenden
  RK4-Integrator für genau eine Vorwärtsauswertung ohne Parameteranpassung.
- `DynamicsDiscovery.designOscillator` und `evaluateStateSpace` delegieren
  direkt an diese Kernbausteine. Die bestehende Optimierung `fitStateSpace`
  bleibt verfügbar.

Die [portierbare Plattformkomposition](PLATFORM.md) bindet nun Konstruktion
und unabhängige Vorwärtsprüfung in `InverseControlDiscovery`. Eine akzeptierte
Trajektorie benötigt zusätzlich den ausdrücklich vorgegebenen RMS-Grenzwert.
Der unveränderliche Request enthält Ziel, Ableitungen, eine einzige
Anregungsquelle, Anfangszustand, Kontrollbox, beide Raster und sämtliche
Arbeitsgrenzen. Discovery-Domain, registrierter Provider, SDK und CLI verwenden
diesen gemeinsamen Ablauf. Diese Ergänzung ändert weder das eingefrorene
Versuchsprotokoll noch dessen historische Ergebnisse.

`MultipleShooting.EvaluationOptions` bietet reine Vorwärtsauswertung ohne
Finite-Differenzen- oder Konvergenzparameter. Ihr Speichercheck reserviert
keine unbenutzte Jacobi-Matrix. Die bisherigen Options- und Resultsignaturen
bleiben verfügbar. Der bevorzugte Projektionsrequest verwendet die neutralen
`BoxBounds`; der ältere `Problem`-Vertrag mit `MultipleShooting.Bounds` bleibt
als kompatibler Adapter erhalten.

Die Projektion meldet `FEASIBLE`, `INFEASIBLE`, `RESOURCE_LIMIT` oder
`NUMERICAL_FAILURE`. Insbesondere wird Unterlauf bei der internen Skalierung
nicht als Unmöglichkeitsbeweis ausgegeben. Ein Abbruch erhält den
Unterbrechungszustand. Die Zähler umfassen fehlgeschlagene Versuche.

Die neue Vorwärtsauswertung besitzt getrennte Zustände: `EVALUATED` sagt aus,
dass die Auswertung vollständig durchgeführt wurde. Ihre gemessene
`observationRms` und die Kontinuitätsprüfung bestimmen, ob sie den gewählten
Genauigkeitsvertrag erfüllt. Dieser Status behauptet keine Optimierungskonvergenz.

## Datenbedarf und Grenzen

Die Zielableitungen sind Eingaben oder stammen aus einer begrenzten symbolischen
Vorbereitung desselben Positionsbaums. Das Verfahren schätzt keine Ableitungen
verrauschter Messungen. Konsistenz der Ableitungen, Anfangszustand und Güte des
Anregungsmodells müssen durch eine unabhängige Vorwärtstrajektorie geprüft
werden. Punktweise erfüllte Gleichungen allein reichen dafür nicht aus.

Die skalierte Projektion wählt unter mehreren zulässigen Steuerungen den
Punkt mit kleinster Referenzabweichung. Boxgrenzen sind Bestandteil des
Vertrags; die optionale gemeinsame Konstruktion erzwingt zusätzlich begrenzte
Steigungen der stückweise linearen Kontrollen. Ein globaler Stabilitätsbeweis
bleibt davon getrennt. Endliche Prüfverfeinerung kann Rasterfehler aufdecken,
beweist aber keinen kontinuierlichen Trajektorienfehler.

Die Standardgrenzen erlauben 4.096 Stichproben, insgesamt 262.144
Projektionsauswertungen und höchstens 256 Auswertungen je Projektion.
Alle Größen sind explizit konfigurierbar innerhalb der dokumentierten
Konstruktorgrenzen. Zahlenbereiche, in denen die Skalierung nicht endlich
darstellbar ist, liefern einen numerischen Status.

## Vergleich und Befund

Das vor dem ersten Lauf festgelegte [Protokoll](PROTOCOL.md) vergleicht sechs
normalisierte Systeme mit denselben neun linearen Kontrollstützstellen,
Kontrollboxen und festen Anfangszuständen. Vier Fälle verändern die
Steifigkeit, zwei die Dämpfung. Die inverse Konstruktion verwendet die
gegebenen Zielableitungen; die bestehende Vorwärtsoptimierung minimiert
Trajektorienabweichungen. Der Unterschied im verwendeten Informationsumfang
ist deshalb Teil des Vergleichsvertrags.

Alle sechs Paare erfüllen die unveränderte unabhängige RMS-Grenze `1e-5` auf
513 Prüfpunkten. Die Vorwärtsoptimierung benötigt einschließlich ihrer
abschließenden Prüfung 312 Vorwärtsauswertungen, die inverse Konstruktion
einschließlich ihrer abschließenden Prüfung sechs. 1.021 zusätzliche
Projektionsauswertungen werden separat ausgewiesen. Dies sind 52-mal weniger
Vorwärtsauswertungen unter diesen Bedingungen; die Messung behauptet keinen
allgemeinen Laufzeitfaktor oder eine Reproduktion des akustischen Versuchs.

Der größte unabhängige RMS beträgt ungefähr `1.6923e-9` beim Vorwärtsverfahren
und `2.9911e-12` beim inversen Verfahren. Ein unerreichbarer Nullzustand wird
als unmöglich erkannt. Inkonsistente Ableitungen erfüllen hingegen die
punktweisen Bedingungen, verursachen aber einen Vorwärts-RMS von ungefähr
`0.5223`; dadurch bleibt der Unterschied zwischen Konstruktion und
Trajektorienprüfung sichtbar.

[Vollständige Einzelwerte und Auswertung](RESULTS.md),
[maschinenlesbare Ergebnisse](results.csv).

## Reproduktion

Java 25 und Maven verwenden dieselben Quellen und Abhängigkeiten wie die
übrigen SDK-Module. Die Vertragstests laufen ohne Netzwerkzugriff, wenn die
Abhängigkeiten bereits lokal vorliegen:

```sh
mvn -P'!product-reactor' -pl regelsuche-discovery-sdk -am \
  -Dtest=BoundedAffineProjectionTest,InverseOscillatorDesignTest,InverseOscillatorDiscoveryTest,MultipleShootingEvaluationTest,MultipleShootingTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Der zusätzliche Vergleich ist ein ausdrücklich einschaltbarer Maven-Test;
sein genauer Schalter und Ausgabepfad stehen im eingefrorenen [Protokoll](PROTOCOL.md).
Die Tests prüfen die Projektionsoptimalität unabhängig durch Aufzählung aller
aktiven Grenzen in niedriger Dimension, Einheitenwechsel, exakte feste
Grenzen, unmögliche Ziele, numerischen Unterlauf, Arbeitsgrenzen,
Unterbrechung sowie unabhängige Trajektorienfehler.

## Erweiterter Vergleich mit Änderungsraten

Das [separate Panel vom 12. Dezember 2026](../inverse-slew-20261212/README.md)
untersucht gleichzeitig veränderliche Kontrollen, tatsächliche Ratenbedingungen,
konsistente symbolische Ableitungen, saubere und verrauschte Differenzen,
Forcing-Mismatch und zwei akustisch skalierte Simulationen. Zwei negative
Entwicklungsstände bleiben erhalten. Auf acht vor der letzten Implementierung
festgelegten analytischen Fällen erfüllt der gekoppelte Pfad sechs zugleich
ratenzulässige und genaue Trajektorien gegenüber null beim unabhängigen
Basispfad, mit deutlich mehr Konstruktionsarbeit. Die fortbestehenden
Ressourcen-, Rausch- und Mismatchgrenzen sind Bestandteil des Befunds. Dieses
Panel ergänzt keine akustische Hardwarefunktion und ersetzt keine Identifikation
unbekannter Dynamik.

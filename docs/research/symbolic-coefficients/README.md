# Kurze rationale Koeffizienten nach der numerischen Suche

Die zuschaltbare Option `EquationSearchOptions.withSymbolicCoefficientRecovery()`
rekonstruiert kurze rationale Koeffizienten auch in Formeln aus den neueren
Koordinatengeneratoren. Das bisherige Profil bleibt unverändert. Der mathematische
Baustein liegt in `regelsuche-math-algorithms`; das bestehende SDK nimmt dieselbe
Optionsinstanz über `RegelsucheDiscovery.discoverEquationsWithOptions` entgegen.

## Vorgehen und Abgrenzung

[SMILE (2026)](https://www.networkscienceinstitute.org/publications/smile-bridging-continuous-optimization-and-discrete-symbolic-recovery)
trennt kontinuierliche Anpassung und diskrete Rekonstruktion. Auch
[MOSAIC-SR (2026)](https://arxiv.org/abs/2609.20997) verbindet numerische
Koeffizientenoptimierung mit symbolischer Reparatur. Dies motiviert einen
begrenzten, eigenständigen Baustein; die beiden vollständigen Verfahren und ihre
angegebenen Wettbewerbsergebnisse werden hier nicht reproduziert.

Bisher prüfte `SimpleConstantSearch` seine bevorzugte Variante vor den späteren
Koordinatengeneratoren. Es band insbesondere Koeffizienten nahe ±1. Die separate
Dezimalrekonstruktion verkürzte nur Koeffizienten innerhalb von 16 ULP auf zehn
signifikante Stellen. Die neue Option erreicht alle abschließend qualifizierten
typisierten Kandidaten und ergänzt Null, ganze Zahlen und rationale Zahlen mit
Nenner bis 16. Ihr Abstand zum geschätzten Koeffizienten ist begrenzt. Ganze
Exponenten-Teilbäume bleiben unverändert, weil kleine Änderungen deren reellen
Definitionsbereich verändern können. Arithmetische Teilbäume werden nicht
weggekürzt; etwa `0*log(x)` behält außerhalb des Logarithmusbereichs seine
undefinierten Zwischenwerte.

Jede Variante muss auf jeder Anpassungszeile und jeder Zeile beider disjunkter
Validierungsanteile verträglich sein. Die Grenze ist 0,1 Prozent des bisherigen
Fehlers oder eine Rundungsreserve von 128 ULP auf einer gemeinsamen Zeilenskala.
Die Skalierung erfolgt vor Subtraktionen und vermeidet Überläufe großer Ziele.
Die Variante darf nur die bereits ausgewählte eigene Ursprungsformel ersetzen.
Die ursprünglichen Modelle, ihre Parameterzählung und der unveränderte Standard
bleiben erhalten. Die Operationenzahl zählt auch neu ausgeschriebene Brüche.

## Ergebnis

Das [vorab festgelegte Protokoll](protocol.md) wurde im lokalen Commit `5f574d0`
festgehalten. Bei 24 konstruierten Rekonstruktionskontrollen werden **24/24**
exakte erwartete Formelbäume zurückgewonnen. Vor der Reparatur ist keiner der
gezielt gestörten Bäume identisch. Auf je 129 getrennten Extrapolationspunkten
ist der Fehler nach der Rekonstruktion jeweils null. Alle Einzelwerte und
beide Ausdrücke stehen in [reconstruction.tsv](reconstruction.tsv).

Dies sind bewusst **Kontrollen des Rekonstruktionsbausteins**: Die numerisch
angenäherten Koeffizienten werden vorgegeben. Die 24 Treffer sind keine 24 neu
entdeckten Gesetze und keine blinde externe Wettbewerbsauswertung. Ein zusätzlicher
Gesamtsuchtest erzeugt 128 affine Messungen mit zwei Eingaben, aktiviert auch die
späten Koordinatengeneratoren, erhält sämtliche ursprünglichen Formeln und prüft
80 externe Werte. Er belegt die Einbindung, keinen zusätzlichen Benchmarkgewinn.

13 gezielte Java-25/Maven-Tests bestanden, darunter die sechs bisherigen Tests
für kurze Dezimalkoeffizienten. Negative Kontrollen verhindern das Löschen echter
kleiner Koeffizienten, Verschlechterungen auf präzisen Beobachtungen, neue Pole
an beobachteten Punkten und Änderungen von Exponenten. Strikte Kompilierung
von Haupt- und Testquellen blieb aktiv.

## Reproduktion

```bash
mvn -B -ntp -pl regelsuche-math-algorithms -am test \
  -Dtest=SymbolicCoefficientRecoveryTest,SymbolicCoefficientSelectionTest,ShortDecimalCoefficientsTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Nach `test-compile` enthält der Klassenpfad die `target/classes`-Verzeichnisse
der Reactor-Abhängigkeiten und `regelsuche-math-algorithms/target/test-classes`.
Die Hauptklasse
`de.regelsuche.math.algorithms.scientific.SymbolicCoefficientRecoveryStudy`
schreibt die TSV-Datei auf die Standardausgabe. Sie benötigt keine externen
Daten, Python-Pakete oder Netzwerkzugriffe.

## Externe historische Wiederholung

Der anschließend eingefrorene [Vergleich auf 482 bereits bekannten ERBench-Ziehungen](../translated-responses/README.md#historischer-erbench-vergleich-nach-dem-einfrieren)
belegt vier zusätzliche bestätigte Identitäten aus zwei Familien. Die Zahl der
Recovery-Treffer steigt insgesamt um eins; numerische Treffer und native
nichtendliche Ausfälle bleiben gleich. Die beiden Ziehungen einer Familie sind
keine unabhängigen Familien. Alle zwölf geänderten ausgewählten Formeln wurden
symbolisch neu geprüft und aus den eingefrorenen portablen Baseline-ASTs mit
Java nativ nachvollzogen, ohne eine Anpassung erneut auszuführen.
Die symbolischen Identitäten gelten algebraisch auf dem gemeinsamen
Definitionsbereich; sie belegen keine globale Gleichheit der Definitionsbereiche.
Eine bereits vorhandene Einschränkung durch `x_2/(1/x_0)` bei `x_0 = 0`
bleibt beispielsweise erhalten, obwohl die Referenz `x_2*x_0` dort definiert ist.

Im getrennten [historischen SRBench-Transfer](../../../research/srbench/formula-transfer/README.md)
auf vier CAVA/PMLB-Tabellen bleiben alle zwölf ausgewählten Formeln und
Vorhersagevektoren gegenüber den Profilen ohne Reparatur identisch. Dort ist
kein zusätzlicher Nutzen gemessen.

Das ist ein kleiner retrospektiver Fortschritt bei der Formelidentität. Eine
aktuelle offizielle Platzierungsverbesserung oder ein allgemeiner Vorteil in
LLM-SRBench wurde nicht gemessen. Dafür bleiben unabhängig eingefrorene,
unverbrauchte externe Familien erforderlich.

# Drei DLMF-Rekurrenzen aus anonymen Zahlenreihen

Jede Aufgabe gibt dem SDK fünf unabhängige Reihen mit bekannten ganzzahligen Parameterwerten x. Es sucht eine Verzögerungsgleichung, deren Koeffizienten Polynome in Index n und Parameter x sind. Eine zurückgehaltene Familie von Parametern prüft, ob derselbe Operator weitere Reihen ohne erneute Anpassung fortsetzt. Die endliche Auswahl aus dem Handbuch prüft drei bekannte Familien. [Vorab fixiertes Protokoll](protocol.md)

## Ergebnis des vorab festgelegten Laufs

| Familie | Ordnung | Grad in n | Grad in x | SDK-Arbeitseinheiten beim Fit | Neue Indizes bei bekannten Parametern | Unbekannte Parameter ab zwei Startwerten | Symbolischer Referenzvergleich |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Tschebyscheff T | 2 | 0 | 1 | 7.326 | 55/55 | 63/63 | exakt gleich |
| Legendre, skaliert | 2 | 1 | 1 | 31.612 | 55/55 | 63/63 | exakt gleich |
| Hermite H | 2 | 1 | 1 | 27.724 | 55/55 | 63/63 | exakt gleich |

Aus je 60 Trainingswerten fand die SDK einen einzigen Operator je Familie. Alle 165 zusätzlichen Werte bei bereits bekannten Parametern und alle 189 Werte bei unbekannten Parametern stimmten mit der unabhängigen Berechnung überein. Alle sechs Zuordnungen zur jeweils falschen Familie wurden verworfen. Jeder der drei gezielt um eins veränderten Referenzwerte fiel an der erwarteten Position auf. Der Test prüft die Abweichung bei eingefrorenen Prognosen. Er misst keine Robustheit bei fehlerhaften Trainingsdaten.

Die Zahlen wurden nach der abschließenden Zähleranpassung des Kerns in [der geprüften SDK-Fassung](https://github.com/carstenartur/Regelsuche/commit/b609c0b9a7daea00b0bf8fdc4f5a58341b5ca27e) erneut gemessen. Der Maven-Reaktor mit Java 25 führte alle drei parametrisierten SDK-Tests erfolgreich aus. Die Arbeitseinheiten stammen aus dem Zähler der Suche. Die frühere Suche mit konstanten Koeffizienten konnte Tschebyscheff separat bei festem x fortsetzen. Hier gibt der Sucher einen einzigen, von x abhängigen Operator zurück. Bei Legendre und Hermite findet er zudem die Indexabhängigkeit. Der [vor dem Lauf gespeicherte Prüfplan](protocol.md) trägt SHA-256 `666bfece5dc47a2e22d0aa41ab11696cb2c4537a48fb56f3d40950c8c6414ed6`.

## Quellen und Vergleich

Die lokale Referenzsammlung [DlmfRecurrenceReference](../../../regelsuche-discovery-sdk/src/main/java/de/regelsuche/sdk/discovery/reference/DlmfRecurrenceReference.java) enthält die Gleichungskennungen der NIST DLMF 1.2.8, die jeweilige Normierung und die Koeffizienten der Referenzoperatoren. Gleichung 18.9.1 benutzt den mittleren Index. Die SDK zählt ab dem ersten Wert im Fenster und setzt daher in der Tabelle den mittleren Index auf n+1. Der Sonderfall beim Tschebyscheff-Startwert T₁ ist durch den vorgegebenen zweiten Anfangswert berücksichtigt. [DLMF-Gleichung 18.9.1](https://dlmf.nist.gov/18.9.E1) · [Tabelle 18.9.1](https://dlmf.nist.gov/18.9.T1)

| Bezeichnung und Ausgangswerte | Referenzoperator in SDK-Indizierung, jeweils gleich null | Unabhängige Berechnung der Werte |
| --- | --- | --- |
| Tschebyscheff, a₀=1, a₁=x | aₙ₊₂ − 2x aₙ₊₁ + aₙ | Gerade Binomialterme in (x+√(x²−1))ⁿ, auch an x=0, ±1 exakt. [18.5.1](https://dlmf.nist.gov/18.5.E1) |
| Legendre mit aₙ=2ⁿPₙ(x), a₀=1, a₁=2x | (n+2)aₙ₊₂ − (4n+6)x aₙ₊₁ + 4(n+1)aₙ | Die Rodrigues-Formel ergibt aₙ als n-te Ableitung von (x²−1)ⁿ geteilt durch n!. Ausmultiplizieren liefert ganzzahlige Koeffizienten. [18.5.5](https://dlmf.nist.gov/18.5.E5) · [Tabelle 18.5.1](https://dlmf.nist.gov/18.5.T1) |
| Hermite, physikalische Konvention, a₀=1, a₁=2x | aₙ₊₂ − 2x aₙ₊₁ + 2(n+1)aₙ | Endliche Summe aus Potenzen von 2x mit Fakultätskoeffizienten. [18.5.13](https://dlmf.nist.gov/18.5.E13) |

Die Skalierung bei Legendre macht die Werte für jedes ganzzahlige x ganzzahlig, etwa 2²P₂(x)=6x²−2. Die Suche erhält die bereits skalierten Werte und den Parameter x. Die Entscheidung für diese Normierung ist Teil der Aufgabendefinition.

## Was die Gleichheitsprüfung bescheinigt

Nach der Modellauswahl vergleicht der Test für jede der drei Verschiebungen jeden Koeffizienten von nⁱxʲ mit der publizierten Zeile in der angegebenen Normierung. Auch alle erwarteten Nullkoeffizienten und vom Modell zugelassenen zusätzlichen Monome werden geprüft. Exakte Koeffizientengleichheit ist eine Identität in ℤ[n,x]. Bei Tschebyscheff und Hermite ist der Koeffizient von aₙ₊₂ gleich 1, bei Legendre gleich n+2. Für n≥0 ist er in allen drei Fällen von null verschieden. Mit den beiden zugehörigen Anfangswerten identifiziert der Operator somit die publizierte Folge für jedes n≥0. Endliche Daten allein bestimmen nur das vom Suchraum ausgewählte Modell.

Die Formeln können außerdem unmittelbar an einer weiteren Darstellung kontrolliert werden. Für Tschebyscheff gilt als formale Potenzreihe (1−2xz+z²)F=1−xz. Ab Grad zwei verschwinden alle Koeffizienten der linken Seite. Für die skalierte Legendre-Reihe ist F=(1−4xz+4z²)^(−1/2). Ableiten ergibt (1−4xz+4z²)F′=(2x−4z)F. Bei Hermite ist die exponentielle erzeugende Funktion F=exp(2xz−z²), also F′=(2x−2z)F. Koeffizientenvergleich liefert jeweils die obigen Zeilen. Diese Herleitung verwendet formale Potenzreihen über ℚ[x] und benötigt keinen von x abhängigen numerischen Konvergenzradius. [Tschebyscheff 18.12.8](https://dlmf.nist.gov/18.12.E8) · [Legendre 18.12.11](https://dlmf.nist.gov/18.12.E11) · [Hermite 18.12.15](https://dlmf.nist.gov/18.12.E15)

Im SDK kann ein bestehendes Modell nach dem Fit lokal einem der drei Referenzeinträge zugeordnet werden. Der Vergleich benutzt keine Netzwerkverbindung. Gleiche Operatoren können bei anderen Anfangswerten andere Lösungen haben.

```java
var bekannteOperatoren = Arrays.stream(DlmfRecurrenceReference.values())
        .filter(referenz -> referenz.matches(modell))
        .toList();
```

Der [JUnit-Versuch](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/DlmfPolynomialRecurrenceTest.java) erzeugt alle Referenzwerte unabhängig von den zum Vergleich verwendeten Rekurrenzzeilen mit BigInteger. Der Aufruf und alle Grenzen stehen im [Protokoll](protocol.md).

## Bekannte Quellenhypothesen vor der blinden Suche prüfen

Der optionale SDK-Einstieg prüft eine andere Frage: Welche benannten Familien erklären bereits die vorliegenden Zahlen und was würden sie als Nächstes vorhersagen? Erst danach führt er die gewöhnliche blinde Suche aus. Die DLMF-Hypothesen erhalten für jede nichtleere Reihe den Parameter x und deren ausdrücklich angegebenen Startindex. Die Prüfung berechnet die Folge ab den **publizierten** Anfangswerten, auch wenn die übergebenen Beobachtungen erst an einem späteren Index einsetzen.

```java
var daten = List.of(new PolynomialRecurrences.Sample(BigInteger.TWO, 0,
        List.of(BigInteger.ONE, BigInteger.valueOf(4))));
var grenzen = new PolynomialRecurrences.Limits(2, 1, 1, 1_000_000, 1024);
var bericht = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(
        daten, grenzen, RecurrenceReferences.Sources.dlmfOnly());

var vereinbar = bericht.priorDlmfChecks().stream()
        .filter(pruefung -> pruefung.status() == RecurrenceReferences.Status.CONSISTENT)
        .toList();
```

Bei x=2 erklären sowohl die skalierten Legendre-Polynome als auch die Hermite-Polynome das Präfix 1,4. Für Index 2 sagen sie **22 beziehungsweise 14** voraus. Die API liefert beide Einträge mit Herkunft und Anzahl der verglichenen Werte. Die blinde Suche liefert bei diesen zwei Beobachtungen `NO_MATCH`. Für das ebenso kurze Präfix 1,2 bleibt von den drei benannten Referenzen nur Tschebyscheff übrig. Dessen bedingte Folgeprognose lautet 7.

- `priorDlmfChecks()` liefert für jede aktivierte Familie den Vergleich mit allen gegebenen Reihen. Eine Abweichung genügt für `CONTRADICTED`. `CONSISTENT` erfordert Übereinstimmung mit jeder Beobachtung und eine errechnete nächste Prognose je nichtleerer Reihe. Leere Eingaben, negative Indizes und erschöpfte Rechengrenzen haben eigene Statuswerte. Je Familie gilt eine eigene Obergrenze von `maximumWork` erzeugten Folgengliedern einschließlich der Vorhersage und `maximumBits` für den Betrag des Parameters und der erzeugten Werte.
- `blind()` enthält das Ergebnis desselben Kernaufrufs wie `discoverPolynomialRecurrence`. Die Suche erhält ausschließlich Beobachtungen und ihre bisherigen Grenzen. `matchingOperators()` vergleicht erst den gewählten Operator exakt gegen den lokalen DLMF-Katalog. Ein Gleichstand zwischen Quellenhypothesen hat keinen Einfluss auf diese Wahl.
- Für einen OEIS-Abgleich wird ein lokaler TSV-Pfad ausdrücklich übergeben, etwa mit `new RecurrenceReferences.Sources(true, Optional.of(katalogPfad), treffer -> ...)`. Jeder Treffer wird während des Lesens an den Callback gemeldet und der Position der Eingabereihe zugeordnet. Der Vergleich verlangt genau den angegebenen Startindex. `oeisScans()` enthält den gelesenen Katalogstand sowie die Eintrags- und Trefferzahl je nichtleerer Reihe. Ein numerischer Teilfolgentreffer identifiziert eine Quellenhypothese. Die Option `false` im ersten Argument aktiviert nur OEIS. [TSV-Format und Katalog](../oeis-recurrences/README.md)

Der Aufruf greift auf keinerlei Netzquelle zu. DLMF umfasst die drei oben dokumentierten Familien. OEIS umfasst die Einträge und Folgenglieder der ausdrücklich ausgewählten Datei. Der [SDK-Test zum Quellenmodus](../../../regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/RecurrenceReferenceModeTest.java) vergleicht die blinde Wahl einschließlich Arbeitseinheiten, Modellgraden und sämtlichen Koeffizienten.

# Ein nachprüfbarer Beweisschritt für die Ramanujan Challenge

Aufgabe 2.1 gibt die Polynome eines unendlichen Kettenbruchs vor. Die SDK kann aus anonymen Zähler- und Nennerfolgen seine Rekurrenz rekonstruieren. Ein separater allgemeiner Prüfer beweist aus den beiden Eingabepolynomen die Konvergenz und liefert rationale Intervalle für den Grenzwert. Der [zusätzliche Identitätsbeweis mit positiven Momenten](../positive-moment-identities/README.md) bestimmt den Grenzwert exakt als 6/(3−π). [Aufgabe 2.1](https://arxiv.org/html/2607.09721v1#S2.SS1) · [DLMF §1.12](https://dlmf.nist.gov/1.12) · [Prüfprotokoll](protocol.md)

## Rekonstruktion aus endlichen Reihen

Alle 40 ersten gewöhnlichen, ungekürzten Konvergenten-Zähler und -Nenner (Index 0 bis 39) bilden zwei separate Reihen mit demselben Parameter. Der Sucher sieht die Werte und den Anfangsindex. Das Modell mit konstanten Koeffizienten bis Ordnung zwei liefert keinen Treffer. Die indexabhängige Suche findet Ordnung zwei und Grad sechs. Ihre Prognosen für die nächsten acht Zähler und acht Nenner stimmen in allen 16 Fällen exakt.

Im zweiten Prüfschritt wird der ganze Operator mit der veröffentlichten Rekurrenz verglichen. Mit den Teilnennern a und den Teilzählern b genügt jede der beiden Reihen u der Gleichung u[n+2] = a[n+2]u[n+1] + b[n+2]u[n]. Die Koeffizienten der entdeckten Gleichung und der aus der Vorlage abgeleiteten Gleichung haben Grad höchstens sechs. Die Orientierungen werden über den konstanten höchsten Verschiebungskoeffizienten abgeglichen. Sieben verschiedene Argumente bestimmen dann jedes dieser drei Polynome exakt. Mit den ursprünglichen beiden Startwerten legt die Gleichung jede Konvergentenreihe eindeutig fest.

## Ein rationales Intervall für den unendlichen Kettenbruch

Für a₀ + b₁/(a₁ + b₂/(a₂ + …)) akzeptiert `RegelsucheDiscovery.proveContinuedFractionConvergence(a,b)` die aufsteigenden ganzzahligen Koeffizienten beider Polynome. Das Verfahren ist hinreichend. Für ein nicht abgedecktes Vorzeichen- oder Wachstumsprofil liefert es ein leeres Optional. Zulässig sind Polynome bis Grad 16 mit Koeffizienten bis 512 Bit. Nach erfolgreicher Prüfung liefert `enclose(depth)` für Tiefen 1 bis 256 die beiden gekürzten rationalen Intervallgrenzen.

1. Ab n=1 prüft der Kern ein einheitliches, von null verschiedenes Vorzeichen von a(n) und positive b(n). Für s=sgn(a(1)) und die üblichen Nenner qₙ sind die normierten Nenner Qₙ=sⁿqₙ positiv. Es gilt A(n)=s·a(n)=|a(n)| für n≥1. Der Anfangswert a₀ darf ein beliebiges Vorzeichen haben.
2. Er bestimmt eine ganze Zahl K≥1 mit A(n)A(n+1)≥K b(n+1) für alle n≥1. Dafür entwickelt er die Polynome in der Binomialbasis am Index 1. Nichtnegative exakte Vorwärtsdifferenzen genügen, weil für jedes ganze m≥0 alle Binomialkoeffizienten in f(1+m)=Σⱼ Δʲf(1) binom(m,j) nichtnegativ sind. Die Grade sind aus den Eingabepolynomen bekannt. Die Prüfung betrifft somit den ganzen Indexbereich.
3. Für die positiven Nenner gilt Q₀=1, Q₁=A(1) und Qₙ₊₁=A(n+1)Qₙ+b(n+1)Qₙ₋₁. Jeder neue Konvergent ist ein gewichtetes Mittel seiner beiden Vorgänger. Die Gewichte sind A(n+1)Qₙ und b(n+1)Qₙ₋₁. Die Intervalle zwischen Nachbarn sind also geschachtelt. Der Quotient aufeinanderfolgender Breiten ist b(n+1)Qₙ₋₁/Qₙ₊₁. Da Qₙ≥A(n)Qₙ₋₁ gilt, ist er höchstens 1/(1+K). Die Breiten gehen geometrisch gegen null. Die Intervalle enthalten folglich genau einen gemeinsamen Grenzwert.

Für die Challenge-Polynome erhält der Kern K=118. Jede folgende Intervallbreite ist höchstens 1/119 der vorherigen. In Tiefe 40 beträgt die Breite gerundet 1,264·10⁻⁸². Zur Gegenprüfung wurden alle Konvergenten bis Tiefe 40 durch einfache rationale Rückwärtsdivision neu berechnet und die Endpunkte mit den SDK-Intervallen verglichen. Beim Kettenbruch mit lauter Einsen umfasst das Intervall den goldenen Schnitt. Ein später Vorzeichenwechsel, eine Singularität und ein Wachstum außerhalb des hinreichenden Kriteriums führen zur Enthaltung.

[Lokaler optionaler Abgleich des Intervalls mit benannten Konstanten aus LIReC](lirec.md)

## Reproduktion

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=RamanujanRecurrenceDiscoveryTest,RamanujanConvergenceTest -Dsurefire.failIfNoSpecifiedTests=false
```

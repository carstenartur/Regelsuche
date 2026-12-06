# Exakte Grenzwerte von Kettenbrüchen aus positiven Momenten

Der Discovery-SDK-Aufruf `discoverContinuedFractionIdentity(a,b,bounds)` erhält die ganzzahligen Koeffizienten der Teilnenner und Teilzähler in aufsteigender Reihenfolge. Er liefert bei Erfolg eine exakte Zahl (A+Bπ)/(C+Dπ), den Beleg und die Zahl der untersuchten Familien. `verifyContinuedFractionIdentity(a,b,witness)` prüft eine vorgelegte Familie unabhängig von der Suchreihenfolge und berechnet die beiden Anfangswerte selbst.

## Beweis für eine Familie von Eingaben

Mit y=u² haben das Gewicht W(y) und der Schrittfaktor H(y) die Form yᵖ(1−y)ᑫ/(1+y)ʳ mit nichtnegativen ganzzahligen Exponenten. Für m≥0 gilt

$$
J_m=\int_0^1 W(u^2) H(u^2)^m\,du>0.
$$

Die Integranden sind auf dem abgeschlossenen Intervall stetig und in seinem Inneren strikt positiv. Ein Beleg nennt die sechs Exponenten und ein ganzzahliges Polynom d. Die Prüfung verlangt d(0)>0 und beweist d(n)>0 für n≥1 mithilfe seiner Vorwärtsdifferenzen. Mit S₀=1, Sₙ₊₁=d(n)Sₙ ist Xₙ₋₁=SₙJₙ positiv. Die Prüfung zeigt für alle n≥1 die Eingaberekurrenz Xₙ=a(n)Xₙ₋₁+b(n)Xₙ₋₂.

Für die Standardkonvergenten P₋₁=1, Q₋₁=0, P₀=a(0), Q₀=1 setze L=a(0)−X₀/X₋₁. Durch Induktion ist Pₙ−LQₙ=Xₙ/X₋₁. Die bestehende Konvergenzprüfung liefert b(n)>0 sowie geschachtelte rationale Einschließungen mit geometrisch gegen null gehender Breite. Zusätzlich verlangt der Momentenprüfer a(n)<0 für n≥1. Damit hat Qₙ das Vorzeichen (−1)ⁿ, während Xₙ positiv ist. Folglich liegt L zwischen jedem Paar benachbarter Konvergenten und ist deren gemeinsamer Grenzwert. Diese Argumentation liefert zugleich Xₙ/Qₙ→0. Der Beweis benötigt keine numerische Schätzung des asymptotischen Wachstums.

## Nachweis der Rekurrenz für alle Indizes

Schreibe die Exponenten von H als (i,j,k), diejenigen von WHᵐ als (p,q,r). Die zu integrierende linke Seite ist WHᵐ mal

$$
d(m)d(m+1)H^2-a(m+1)d(m)H-b(m+1).
$$

Die Prüfung sucht eine rationale Stammfunktion der Form WHᵐ u(1−y)(1+y)¹⁻²ᵏ T(y,m). Die Faktoren u(1−y) machen beide Randbeiträge null. Nach Differenzieren und Beseitigen des Nenners (1+y)²ᵏ bekommt man eine gewöhnliche Polynomgleichung in y für T. Die Multiplikatoren auf der Diagonalen des Koeffizientenvergleichs sind 1+2p+2ℓ für den Koeffizienten von yˡ. Sie sind für alle m≥0 strikt positiv.

Sei M das Maximum der y-Grade auf der linken Seite und D die obere Grenze für den m-Grad der drei Eingabekoeffizienten. Der Prüfer setzt Grad(T)≤M. Der ℓ-te durch Dreiecksauflösung gewonnene Koeffizient ist eine rationale Funktion von m. Sein Nenner ist ein Teiler des Produkts der ersten ℓ+1 Diagonalglieder, sein Zähler hat Grad höchstens D+ℓ. Dies folgt induktiv, da sämtliche Koeffizienten der Ableitung in m höchstens linear sind. Nach Multiplikation mit dem gemeinsamen Nenner haben die beiden noch offenen Randkoeffizienten der Polynomgleichung Grad höchstens D+M+1 in m. Der Prüfer verifiziert ihr Verschwinden an D+M+2 verschiedenen ganzzahligen Stellen und damit als Identität. Eine erfolglose Suche nach dieser speziellen Stammfunktion ergibt keine Aussage über andere Beweiswege.

## Exakte Anfangswerte und Suche

Mit z=1+u² wird das jeweilige Moment zu einem Laurentpolynom in z. Nichtnegative Potenzen integriert der Kern durch Ausmultiplizieren. Für Iₖ=∫₀¹(1+u²)⁻ᵏ du ergibt die Ableitung von u/(1+u²)ᵏ⁻¹ die Rekurrenz

$$
I_1=π/4,\qquad I_k=\frac{2k-3}{2k-2}I_{k-1}+\frac{1}{2^k(k-1)}.
$$

Damit werden alle Momente exakt als Paar rationaler Koeffizienten von 1 und π berechnet. Die Suche löst aus drei benachbarten Momenten beide Koeffizientengleichungen für d(n) und d(n−1), verlangt Übereinstimmung an den überlappenden Stellen und interpoliert ein Polynom beschränkten Grades. Nur die unabhängige Prüfung der Identität für alle Indizes kann es zum Beleg machen. Die Grenzen betreffen die Exponenten (0–4), den Skalierungsgrad (0–8) und die Anzahl tatsächlich untersuchter Familien. Familien mit proportionalen Koordinaten können bei der Ermittlung der Skala ausscheiden. Ein vorgelegter Beleg bleibt separat prüfbar.

## Befunde

| Eingabe | Untersuchte Familien | Identifizierter Wert |
|---|---:|---|
| Ramanujan Challenge 2.1 | 381 | 6/(3−π) |
| Verwandte Entwicklungskontrolle | 350 | 66π/(3π−10) |
| Unabhängig gewähltes, verdecktes Transferproblem | 431 | 520π/(5π−16) |

In allen drei Läufen waren der größte Exponent 2, der höchste Skalierungsgrad 3 und das Familienbudget 702. Der erste Beleg hat W=y(1−y)/(1+y)², H=y(1−y)²/(1+y)² und d(n)=2(n+1)(2n+3)(5n+1). Die Integrale ergeben J₀=(π−3)/2 und J₁=11−7π/2. Daraus folgt der Wert direkt mit a(0)=−42 und d(0)=6.

Das veröffentlichte Beweisverfahren zur Challenge war bei der Entwicklung bekannt. Insbesondere wurden die beiden rationalen Integranden für die Anfangswerte aus dieser Quelle hergeleitet. Die Produktsuche selbst erhält nur die Eingabepolynome und Grenzen und enthält keine Challenge-Koeffizienten. Der zweite Eintrag ist eine speziell konstruierte, vor der Implementierung festgehaltene Transferkontrolle. Die Auswertung berichtet die Ergebnisse für diesen endlichen Suchraum. [Lösung der Veranstalter, Abschnitt 4](https://ramanujanmachine.com/wp-content/uploads/2026/08/Ramanujan_Challenge_Proofs_02_08.pdf#page=12) · [Prüfprotokoll](protocol.md)

Für die dritte Eingabe standen nur die beiden Polynome in aufsteigenden Potenzen zur Verfügung, a=[−5440,−13876,−11288,−2912] und b=[−6240,−23328,242592,1257120,2086080,1427328,338688]. Ein unabhängiger Aufgabensteller gab sie erst nach Fixierung des Finders frei und hielt den analytisch bestimmten Sollwert bis nach der ersten Ausgabe zurück. Der Finder erhielt weder die Gewichtung noch die Normierung. Er lieferte W=y(1−y)²/(1+y), H=y(1−y)², d(n)=1386+3561n+2916n²+756n³ und den Wert 520π/(5π−16). Als unabhängige Kontrolle kann man Uₘ=∫₀¹ H(u²)ᵐ/(1+u²) du verwenden. U₀=π/4, U₁=16/5−π und U₂=832/3465−4U₁. Aus den Beta-Integralen für Kₘ=Uₘ₊₁+4Uₘ folgt Kₘ/Kₘ₋₁=8m(2m−1)(7m+6)/[3(6m+1)(6m+5)(7m−1)]. Diese Rechnung bestimmte den externen Sollwert. Der Java-Test prüft ihn nach der Suche. Das ist ein einzelner kontrollierter Transfer innerhalb derselben Momentenklasse.

Die Reihenfolge des Transfertests war Protokoll, eingefrorener Finder, Freigabe der beiden Eingabepolynome, erste Prognose und schließlich Freigabe des Sollwerts. Die nachträglich veröffentlichten Archiv-Commits enthalten dieselben Git-Bäume wie die lokalen Stände vor der Aufgabe. Das belegt den Inhalt der eingefrorenen Fassungen. Die zeitliche Reihenfolge stammt aus dem lokalen Versuchsprotokoll. [Archiv des Protokolls](https://github.com/carstenartur/Regelsuche/commit/cc8f46322709ea302207592c68fea9433b76c684) · [Archiv des Finders vor dem Transfertest](https://github.com/carstenartur/Regelsuche/commit/d19bb587c7ae14e78c54537d190c21b6f7032f25)

Eine unabhängige Rechnung in SymPy 1.14 differenzierte die jeweils gefundene Stammfunktion mit symbolischem m und integrierte beide Startfunktionen direkt. Alle drei Ableitungsidentitäten vereinfachten sich im rationalen Funktionenkörper exakt zu null, die ermittelten Stammfunktionspolynome hatten die y-Grade 4, 2 und 4. Alle sechs Anfangsintegrale und alle drei Grenzwerte stimmten mit Java überein.

```bash
mvn -pl regelsuche-discovery-sdk -am test -Dtest=PositiveMomentIdentityTest -Dsurefire.failIfNoSpecifiedTests=false
```

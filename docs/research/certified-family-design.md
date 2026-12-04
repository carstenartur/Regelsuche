# Unendliche Familien, Gitterenergien und komprimierte Zustände prüfen

Diese Forschungsseite beschreibt ausführbare, begrenzte Suchverfahren mit
Belegen für ausdrücklich definierte unendliche Familien. Stand: 4. Dezember 2026.
Der Ausgangsstand ist `c8f7559244d6e78f9f4d6350fbcc4f3797e8fe5c`.

## Umfang und Informationsgrenze

Die Eingabe enthält die Modellklasse und eine endliche Suchgrammatik. Kandidaten
werden aus dieser Grammatik erzeugt; die Produktionsimplementierung enthält keine
Antworttabellen für die unten benannten Beispiele. Exakte rationale Rechnung,
unabhängige Prüfung und gemeinsame Grenzen für Arbeit, Speicherzellen, Laufzeit,
Bitlängen und Abbruch bestimmen, welche Ergebnisse ausgegeben werden.

`complete` bezeichnet die ausgeschöpfte endliche Suchgrammatik. Ein einzelnes
Familienzertifikat kann unabhängig davon für unendlich viele Tiefen oder Längen
gelten. Ein Suchabbruch widerlegt keine mathematische Behauptung. Bereits geprüfte
Kandidaten bleiben gegebenenfalls als zulässige, noch nicht vollständig verglichene
Ergebnisse erhalten.

| Anregung | Implementierter Vertrag | Grenze |
| --- | --- | --- |
| Familie 229 | Rekursive Bäume mit geometrisch verteilten Verzweigungszuschlägen und konserviertem Fluss | Beweist eine Kapazitätsuntergrenze; Kanalrekonstruktion braucht zusätzlich das passende probabilistische Theorem. |
| Familie 090 | Exakte Energiebänder für unendliche rationale zweidimensionale Gitter und inverse Potenzmischungen; endliche Koeffizientensuche | Vergleicht deklarierte Konkurrenten. Vollständige Dreiecksgitteroptimalität wird als externe Voraussetzung benannt. |
| Familie 269 | Exaktes lokales Projektorkriterium für alle hinreichend langen Ringketten und alle Kopplungen einer Box | Keine allgemeine Haldane-, Laughlin- oder zweidimensionale Stabilitätsaussage. |
| Familie 265 | Rationale periodische Matrixproduktzustände: Synthese, Norm, Energie, Grundraumgewicht und bestimmte nichtverschwindende Familien | Ein eindimensionaler konstruktiver Verbraucher; kein allgemeiner effizienter PEPS-Algorithmus. |

## 1. Rekursive Baumkapazität

Eine Familie wird durch ganze Zahlen $b,c\ge1$, $q\ge2$, einen rationalen
Parameter $0<\lambda<1$ und die positive Wurzelmasse $m$ beschrieben. Auf Tiefe
$n\ge1$ gibt es

$$N_n=b^n c^{1+\lfloor\log_q n\rfloor}$$

Knoten. An Tiefen $q^k$ hat jeder Elternknoten $bc$ Kinder, sonst $b$. Der Fluss
$\theta_n=m/N_n$ ist deshalb exakt konserviert. Geprüft wird für jeden Strahl

$$\sum_{n\ge1}(\lambda^{-2n}\theta_n)^2\le1.$$

Im kritischen Fall $b\lambda^2=1$ ergibt die Zusammenfassung der Tiefen
$q^k\le n<q^{k+1}$ die geometrische Reihe

$$\sum_{n\ge1}(\lambda^{-2n}\theta_n)^2
 = m^2\frac{q-1}{c^2-q},\qquad c^2>q.$$

Bei $b\lambda^2>1$ wird mit $r=(b\lambda^2)^{-2}<1$ die gültige obere Schranke
$m^2r/[c^2(1-r)]$ verwendet. Der unabhängige Prüfer kontrolliert die umgestellten
Ungleichungen und ihre positiven Nenner. Endliche Tiefen werden nicht als Beweis
eines Grenzwerts verwendet.

Die Suchgrammatik $b\in\{3,4\}$, $c\in\{1,2,3\}$, $q\in\{2,3\}$,
$\lambda=1/2$, $m=1$ und Höchstverzweigung zwölf prüft zwölf Kandidaten.
Sie wählt Höchstverzweigung acht mit Potentialschranke $1/2$. Die unabhängige
Summe bis Tiefe 127 ist $127/256$. Die gewöhnliche kritische Viererverzweigung
liefert keinen Beleg. Weitere Tests verwenden $b=9,c=3,q=4,\lambda=1/3$
mit Schranke $3/5$ sowie eine überkritische Familie.

SDK-Einstieg: `RecursiveTreeSdk.search`, `certify`, `verify`. Die Suche minimiert
die Höchstverzweigung unter den Kandidaten, für die diese hinreichenden Regeln
einen Beleg liefern. Sie sucht nicht über alle unendlichen Bäume.

## 2. Unendliche Gitterenergien und Wechselwirkungsentwurf

Ein Gitter wird durch die rationale quadratische Form
$Q(x,y)=a x^2+2bxy+c y^2$ beschrieben. Der Prüfer fordert ein mitgeliefertes
$\mu>0$ und kontrolliert exakt $Q\succeq\mu I$. Konkurrenten einer Suchanfrage
müssen dieselbe Determinante haben, also dieselbe Dichte.

Die Potentialgrammatik besteht aus endlichen Mischungen
$g(t)=\sum_j a_j t^{-s_j}$ mit ganzen $s_j\ge2$. Koeffizienten dürfen für den
Vergleich vorzeichenbehaftet sein. Die Energie zählt geordnete Paare:
$E(Q,g)=\sum_{(x,y)\ne(0,0)}g(Q(x,y))$.

Für jede Potenz wird im Quadrat $\max(|x|,|y|)\le R$ exakt summiert. Außerhalb
des Quadrats hat Schale $k$ genau $8k$ Punkte, und $Q\ge\mu k^2$. Daher ist

$$\sum_{\max(|x|,|y|)>R}Q(x,y)^{-s}
 \le \frac{8\mu^{-s}R^{2-2s}}{2s-2}.$$

Der Prüfer summiert unabhängig nach Schalen und benutzt die äquivalente
Integralrestschranke. Negative Koeffizienten drehen die Intervallenden um.
Ein Entwurf wird nur akzeptiert, wenn die obere Zielenergie um mindestens die
angefragte Marge unter allen unteren Konkurrenzenergien liegt.

Der Consumer sucht in der Koeffizientenmenge $\{-1,0,1\}$ für $t^{-3}$.
Er belegt bei $R=4$ einen Abstand von mehr als zehn zwischen dem Quadratgitter
$Q=I$ und $Q=\operatorname{diag}(1/2,2)$ zugunsten des Quadratgitters.
Bei vertauschtem Ziel findet die vorzeichenbehaftete Suche einen negativen
Koeffizienten. Dies behauptet weder physikalische Stabilität solcher attraktiven
Potentiale noch globale Optimalität unter anderen Konfigurationen. Ein größeres,
unabhängig berechnetes Quadrat dient als Kontrolle der Energiebänder.

Für ausschließlich nichtnegative Koeffizienten prüft `triangularObstruction`
die hinreichende Klasse vollständig monotoner Funktionen: Jede alternierende
Ableitung ist ein positiver steigender Fakultätsfaktor mal $t^{-s-k}$.
`verifyObstruction` bindet die Quelle und verlangt die ausdrücklich sichtbare
Abhängigkeit vom [Theorem der Familie 090](https://github.com/openai/math/blob/main/lean/docs/090.md).
Unter diesem externen Theorem ist ein strikt niedrigerer Energiewert als beim
dichtegleichen Dreiecksgitter ausgeschlossen. Der Java-Prüfer führt keinen
Lean-Beweis dieses Theorems aus. Ein negativer Einzelkoeffizient bedeutet nur,
dass diese hinreichende Klassenerkennung nicht greift.

SDK-Einstieg: `LatticeEnergySdk.search`, `certify`, `verifyDesign`,
`triangularObstruction`, `verifyObstruction`.

## 3. Lokale Rechnung mit einer Aussage über alle Ringlängen

Die Quelle ist ein reeller rationaler symmetrischer Zweiplatzprojektor $h$.
Symmetrie und $h^2=h$ werden exakt geprüft. Für ein offenes Cluster mit $m\ge3$
Plätzen konstruiert der Erzeuger $H_m=\sum_{i=1}^{m-1}h_{i,i+1}$ und den
vorhandenen LDL-Beleg für $H_m^2\succeq\gamma_m H_m$. Der eigene Familienprüfer
rekonstruiert das Cluster eintragsweise aus den ursprünglichen lokalen Daten.

Mit $\ell=m-1$ und Ringlänge $N\ge2\ell+1$ gilt für die Summe $A$ aller
übersetzten quadrierten Clustersummen

$$\ell\gamma_m H_N\preceq A\preceq(\ell-1)H_N^2+H_N.$$

Benachbarte Antikommutatoren haben im rechten Vergleich denselben Koeffizienten.
Die übrigen Differenzterme sind nichtnegative Produkte disjunkter Projektoren.
Damit gilt für alle diese Längen

$$H_N^2\succeq\frac{(m-1)\gamma_m-1}{m-2}H_N.$$

Die Schranke muss strikt positiv sein. Unabhängige positive Kantengewichte
$w_i\in[a,b]$ bewahren den Kern und erfüllen $H_w\succeq aH_N$; die uniforme
Schranke wird deshalb mit $a$ multipliziert. Es wird ein Abstand des positiven
Spektrums zu null bewiesen. Ein nichtleerer Nullraum folgt daraus allein nicht.

Das Kriterium ist bekannte Mathematik, hier als quellgebundener exakter
Such- und Prüfpfad implementiert. Die zugrunde liegende Knabe-Schranke ist etwa
in [Gosset–Mozgunov, Theorem 1](https://doi.org/10.1063/1.4962337) dargestellt.
Die Implementierung nutzt die konservative Längenbedingung $N\ge2m-1$.

**Nichtkommutierende Kontrolle:** Der AKLT-Projektor in kartesischer
Spin-eins-Basis ist $h=(I+S)/2-|\Omega\rangle\langle\Omega|/3$. Die generische
Suche akzeptiert für vier Plätze $\gamma_4=2/5$ und folgert exakt $1/10$ für
jede Ringlänge $N\ge7$. Der Dreiercluster erfüllt mit diesem Kandidaten die
positive Schwelle nicht. Zusätzlich werden diagonale und rationale nichtdiagonale
Produktprojektoren sowie manipulierte Quellen, Schranken und Längen geprüft.

SDK-Einstieg: `QuantumChainSdk.searchGap`, `verifyGap`.

## 4. Komprimierte Zustände suchen und ihre Fehler begrenzen

Für rationale Tensoren $A^s$ der Bindungsdimension $D$ ist die Amplitude des
periodischen Matrixproduktzustands $\operatorname{tr}(A^{s_1}\cdots A^{s_N})$.
Mit der Transfermatrix $T=\sum_s A^s\otimes A^s$ gilt

$$\|\psi\|^2=\operatorname{tr}(T^N),\qquad
\langle\psi,H_N\psi\rangle=N\operatorname{tr}(T_h T^{N-2}).$$

Binäre Matrixpotenzierung arbeitet mit Dimension $D^2$. Der Prüfer rekonstruiert
die lokalen Transferbeiträge in anderer Summationsordnung und kontrolliert den
ursprünglichen Familienlückenbeleg. Bei oberer Kopplung $b$ und geprüfter
uniformer Schranke $\Delta$ erhält er

$$\frac{\|P_0\psi\|^2}{\|\psi\|^2}
 \ge \max\left(0,1-\frac{b\langle\psi,H_N\psi\rangle}{\Delta\|\psi\|^2}\right).$$

$P_0$ projiziert auf den gesamten Nullraum. Eine eindeutige Grundzustandsrichtung
wird nicht behauptet. Nullzustände werden zurückgewiesen. Die Suchgrammatik
enumeriert Tensoreneinträge aus einem angegebenen rationalen Alphabet.

Ein weiterer unabhängiger Beleg prüft lokale Auslöschung
$\sum_{cd}h_{ab,cd}A^cA^d=0$ und eine Wortrekurrenz $BM=\lambda B$ mit
$\lambda\ne0$, $\operatorname{tr}B\ne0$. Der Wortpräfix für $B$ und das
wiederholte Symbol für $M$ werden gesucht. Dann ist die Amplitude
$\lambda^r\operatorname{tr}B$ für jedes $r\ge0$ ungleich null: ein echter
Grundzustandsbeleg für alle deklarierten Längen, unabhängig von numerischer
Extrapolation.

Die Tests vergleichen sechs Spins gegen vollständige Basiswort-Enumeration.
Ein angenäherter Produktzustand erhält Grundraumgewicht mindestens $2/5$.
Der SDK-Consumer kontrahiert einen GHZ-Zustand mit **einer Million Spins** bei
$D=2$ exakt: Normquadrat zwei, Energie null, Grundraumgewicht eins. Die Familie
besitzt zusätzlich den Wortrekurrenzbeleg. Das ist ein bekannter strukturierter
Zustand, kein Nachweis generischer effizienter Quantensimulation. Für den
nichtkommutierenden AKLT-Verbraucher wird ein rationaler Quaternionen-MPS mit
$D=4$ und zwanzig Spins geprüft: Normquadrat $4\cdot3^{20}+12$, Energie null.

SDK-Einstieg: `QuantumChainSdk.searchState`, `analyze`, `verifyState`,
`findGroundFamily`, `verifyGroundFamily`.

## Kosten, Reproduktion und verbleibende Grenzen

`CertifiedFamilyConsumerTest` misst für die zwölf Baumkandidaten 414 und für
die drei Gitterpotentiale 61.858 deklarierte Arbeitseinheiten, einschließlich
erfolgloser Kandidaten und interner unabhängiger Prüfungen. Dies sind keine
Wandzeitmessungen. Die zusätzlichen Kontrollprüfungen in JUnit werden getrennt
ausgeführt. Die späteren Änderungen zur Lesbarkeit betreffen den Quantenpfad;
die Baum- und Gittermessung bleibt unverändert.

Java 25 und Maven 3.9.9 oder neuer innerhalb der 3.x-Reihe:

```bash
mvn -B -ntp -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am verify
mvn -B -ntp -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am test \
  -Dtest=RecursiveTreeCapacityTest,LatticeEnergySearchTest,LocalProjectorChainsTest,AkltChainCertificateTest,MatrixProductStatesTest,QuantumChainSdkTest,CertifiedFamilyConsumerTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Der externe Consumer `example.FamilyCertificates` führt vier SDK-Verbraucher aus und ist im gemeinsamen Maven-Beispielrunner enthalten.

Die CI kompiliert die neuen Produktions- und Testpakete zusätzlich mit
`-Xlint:all -Werror`. Keine Laufzeitabhängigkeit, Qualitätsgrenze oder Ausnahme wurde
hinzugefügt. Die allgemeinen externen Forschungsziele bleiben offen: beliebige
rekursive Bäume, sichere physikalische Potentiale gegen sämtliche Konfigurationen,
beliebige zweidimensionale PEPS und das vollständige Stabilitätstheorem der
Familie 269 werden durch diese Verträge nicht erledigt.

Siehe auch: [Strukturentdeckung für Operatoren](structured-operator-discovery.md),
[bisherige endliche Zertifikate](cross-domain-certificates.md) und
[Strategien-Index](strategies.md).

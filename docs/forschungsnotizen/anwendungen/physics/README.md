# Quadratische Koinzidenzgitter und Robustheit logarithmischer Modelle

Diese kleine, vollständig offline ausführbare Untersuchung prüft vier konkrete
Übertragungen der Projektideen. Sie liefert eine vollständige klassische
Gitterkontrolle, zwei geometrische Literaturbeispiele, einen zertifizierten
endlichen Robustheitsradius für ein Riemann-Gas und zwei chemische
Unsicherheitsszenarien. Die Rechnung benötigt **nur Python ab 3.10 und dessen
Standardbibliothek**. Alle Zahlen unten stammen aus `results.json` und den
zugehörigen TSV-Dateien; die externen Quellen liefern die Modelle und
veröffentlichten Parameter, nicht unsere Vergleichsergebnisse.

```sh
python3 docs/forschungsnotizen/anwendungen/physics/reproduce.py
python3 -m unittest discover -s docs/forschungsnotizen/anwendungen/physics -v
```

Alternativ im Verzeichnis dieser Datei `python3 reproduce.py` ausführen.
`--output VERZEICHNIS` wählt ein anderes Ergebnisverzeichnis;
`--skip-timings` lässt die separaten Laufzeitdiagnosen weg. Die zwölf Tests
prüfen unter anderem eine unabhängige Restklassenaufzählung, die klassische
Faktorisierungsformel, bekannte Greedy-Zeugen, alle Zustände des Gasmodells
und die Auswirkungen der chemischen Unsicherheit. Ein vollständiger Lauf
benötigt hier wenige Sekunden; eine große Suchkampagne wird nicht gestartet.

## 1. Greedy-Auswahl gegen alle klassischen Quadratgitterkandidaten

**Hypothese.** Vielleicht bietet die Greedy-Auswahl bei begrenzter Zellgröße
eine nützliche Vorauswahl kommensurabler Drehwinkel.

**Umsetzung.** Ein klassischer Quadratgitterindex ist genau eine positive
Zahl, deren Primfaktoren sämtlich 1 modulo 4 sind. Primitive Darstellungen
`Σ = a² + b²`, `a > b > 0`, `ggT(a,b)=1`, mit unterschiedlicher Parität
parametrisieren die nichttrivialen Kandidaten. Vorzeichen, Spiegelung und
Vierteldrehung werden über das Quadratgittersymmetriesystem D4 identifiziert:
Aus `(a²−b², 2ab)` werden der größere Kosinus- und der kleinere
Sinuszähler, also ein Winkel in `(0°,45°)`. **Ein Index kann mehrere
verschiedene Winkel liefern.** Die vollständige klassische Beschreibung
und die Zahl `2^ω(Σ)` der orientierten CSLs stehen bei
[Baake, §3.1, Gleichungen (3.3)–(3.6)](https://arxiv.org/pdf/math/0605222).
Nach zusätzlicher Spiegelidentifikation zählt der Prüfer für `Σ>1` genau
`2^(ω(Σ)−1)` Kandidaten.

Die Greedy-Folge wird aus ihrer Zulässigkeitsdefinition neu berechnet:
Ein Offset wird nur aufgenommen, wenn für jede Primzahl mindestens eine
Restklasse frei bleibt. Die Formel `2g+1` wird **nicht** als Filter zur
Erzeugung der Folge verwendet. Erst danach wählen wir die klassischen
Winkel mit einem so gewonnenen Index aus. Die endliche Eigenschaft
`g in G ⇒ alle Primteiler von 2g+1 sind 1 mod 4` wird geprüft; ihre
unendliche Fortsetzung bleibt die in der
[vorhandenen Projekteinordnung](../../einordnung/) abgegrenzte offene
Behauptung. Die Umkehrung ist bereits falsch: **29 ist ein klassischer
CSL-Index, aber `g=14` fehlt.** Die Offsets 30, 32 und 242 sind vorhanden
und liefern die Indizes 61, 65 und 485.

Die Budgets `61,485,1000,2001`, die zwei Literaturzielwinkel `5,21°`
und `10,4°` sowie das gleichmäßige Raster `1°,2°,…,44°` stehen als
Konstanten vor der Enumeration fest. Das Raster sind **synthetische
Prüfziele**, keine zusätzlich beobachteten physikalischen Winkel.
Der triviale Index 1 wird in sämtlichen Verfahren ausgeschlossen.

| Maximales Σ | Klassische Indizes / Winkel | Greedy-Indizes / Winkel | Mittlerer Rasterfehler klassisch | Mittlerer Rasterfehler Greedy | Rasterziele innerhalb 0,1°: klassisch / Greedy |
|---:|---:|---:|---:|---:|---:|
| 61 | 9 / 9 | 8 / 8 | 1,983069° | 2,376587° | 2 / 2 |
| 485 | 63 / 78 | 48 / 61 | 0,271320° | 0,360888° | 18 / 12 |
| 1000 | 122 / 158 | 87 / 116 | 0,134824° | 0,199366° | 30 / 20 |
| 2001 | 235 / 319 | 156 / 218 | 0,061389° | 0,108306° | 38 / 29 |

**Befund.** Bei identischem Zellindexbudget ist der mittlere Fehler der
Greedy-Teilmenge in allen vier Fällen größer. Die vollständige Menge kann
bei einem einzelnen Ziel nie schlechter sein als ihre Teilmenge; diese
Aussage folgt bereits aus der Mengeninklusion und ist kein neu
entdeckter physikalischer Effekt. Der Versuch quantifiziert die verlorene
Abdeckung und die eingesparten Kandidatenauswertungen. Bei Budget 485
fallen diese von 78 auf 61 je Ziel, also um rund 21,8 Prozent.

**Was „gleiche Kosten“ hier bedeutet.** Derselbe maximale Zellindex
beschränkt die zulässige Zellfläche, aber nicht automatisch die gesamte
Rechenarbeit. Zusätzlich wird deshalb ein vorab festgelegter klassischer
Vergleich ausgeführt: Sortierung nach `(Σ,Kosinuszähler,Sinuszähler)` und
Abschneiden nach genau so vielen Winkeln wie in der Greedy-Auswahl.
Dieser `classical_index_prefix` hat denselben Zellindexdeckel und dieselbe
Zahl von Kandidatenbewertungen, verwendet aber eine andere Winkelmenge.
Seine mittleren Rasterfehler betragen `2,528172°`, `0,360319°`,
`0,187317°`, `0,093349°`. Die Greedy-Auswahl ist beim kleinsten Budget
besser, bei den drei größeren schlechter. Eine generelle Überlegenheit
bei gleichem Auswertungsbudget zeigt dieser Test nicht.

`timings.json` enthält fünf tatsächlich gemessene, abwechselnde Läufe je
Verfahren und Budget. Erzeugung und Bewertung aller 46 Zielwinkel werden
getrennt ausgewiesen. Unsere Referenzimplementierung erzeugt die
Greedy-Auswahl durch klassische Enumeration plus direkte Greedy-Prüfung;
deren gesamte Zusatzarbeit wird mitgezählt. Auf diesem Lauf bei Budget
485: Erzeugungsmediane etwa `0,085 ms` klassisch und `0,705 ms` mit
Greedy; Bewertungsmediane etwa `0,674 ms` und `0,516 ms`. Das sind
Umgebungsdiagnosen für diese Implementierung, keine Aussage über den
bestmöglichen Generator oder teure physikalische Simulationen. Identischer
Bewertungsaufwand wird nur im expliziten Modell „eine Bewertung pro
Winkel“ gezählt. Die JSON-Datei nennt die Umgebung und alle Stichproben.

**Folgerung.** Greedy liefert überprüfbare Beispiele, aber dieser Versuch
belegt keine bessere Approximation oder geringere Gesamtkosten als die
klassische Kontrolle. Für ein späteres physikalisches Design müssten
Zielgröße, Bewertungsmodell und Kosten einschließlich Vorberechnung neu
festgelegt werden.

## 2. Zwei Literaturparameter und eine exakte Σ61-Registrierung

### Optisches Quadratgitter

[Meng et al., Nature 615 (2023), 231–236](https://doi.org/10.1038/s41586-023-05695-4)
berichten den experimentellen Winkel `5,21°` und verwenden in den Methods
den kommensurablen Ersatz `θ=2 arctan(1/22)`. Ein
[frei zugängliches Autoren-PDF](https://ioe.sxu.edu.cn/docs/2023-03/ab7f0cd77b3b45b4bf5de73e9ef615c2.pdf)
enthält die Angaben auf S. 233 und im Abschnitt „Band structures and flat
band“. Die Methods erläutern auch die Anpassung gleicher Gitterkonstanten
trotz der unterschiedlichen Laserwellenlängen.

Die eigene exakte Geometrie ergibt

\[
\Sigma=22^2+1^2=485,\qquad
R={1\over485}\begin{pmatrix}483&-44\\44&483\end{pmatrix},
\quad\theta\approx5{,}205124405°.
\]

Eine primitive gemeinsame Zelle hat Basis `(22,1),(-1,22)`, Seitenlänge
`√485 a` und Fläche `485 a²`. Der Schwebungsabstand
`a/(2 sin(θ/2))=√485 a/2` ist halb so lang wie diese primitive
gemeinsame Zellseite. Beide Längen sollten nicht gleichgesetzt werden.
Die Rechnung bestätigt den geometrischen Parameter; Bandbreiten,
Kopplungen und ein Flachband werden hier nicht berechnet.

### Verdrehtes SrTiO₃

[Kim et al., ACS Nano 19 (2025), 39714–39724](https://doi.org/10.1021/acsnano.5c11685)
untersuchen `10,4°` und `Σ61`. Bibliografie:
[PubMed 41223145](https://pubmed.ncbi.nlm.nih.gov/41223145/).
Für die zugängliche vollständige Modelldefinition verwenden wir ausdrücklich
den [Autorenpreprint arXiv:2502.20738v1](https://arxiv.org/pdf/2502.20738v1),
S. 5, 8–9 und Fig. 1. Er definiert Sr-, Ti- und O-CSL durch die
senkrechte Ausrichtung gleicher Ionen innerhalb **einer** Moiré-Zelle;
non-CSL bezeichnet Bereiche ohne solche Ausrichtung. Die Arbeit
beschreibt eine SrO/TiO₂-Terminierung und ordnet Sr-/Ti-Bereichen
sechsfache, O-/non-Bereichen fünffache Ti-O-Koordination zu. Das sind
Ergebnisse ihres räumlichen Strukturmodells, keine Ausgaben unseres
zweidimensionalen Rechners.

Der ideale kommensurable Winkel ist

\[
\theta=2\arctan(1/11)\approx10{,}388857815°,
\qquad R={1\over61}\begin{pmatrix}60&-11\\11&60\end{pmatrix}.
\]

Hier reduziert sich `11²+1²=122` um den gemeinsamen Faktor zwei.
Für **diese positive Rotation** ist eine primitive CSL-Basis
`v=(6,−5), w=(5,6)`, mit `R⁻¹v=(5,−6)` und `R⁻¹w=(6,5)`.
Determinante und Zellfläche sind 61, die Seitenlänge ist `√61 a`.
Die ebenfalls oft naheliegenden Vektoren `(6,5),(-5,6)` gehören zur
entgegengesetzten Drehrichtung; sie erfüllen die obige Matrixprüfung nicht.

Die ideale kubische Basis in Einheiten von `a` lautet
`Sr=(0,0,0)`, `Ti=(1/2,1/2,1/2)`,
`O=(1/2,0,1/2),(0,1/2,1/2),(1/2,1/2,0)`.
In der Projektion überlagern sich Ti und das apikale O, bleiben aber
verschiedene Atome auf verschiedenen Höhen. Eine untere Projektion und
ihre um `R` gedrehte Kopie werden mit rationalen Koordinaten verglichen.
In der halboffenen primitiven Zelle finden sich genau eine Sr-, eine Ti-,
zwei planare O- und eine apikal projizierte O-Koinzidenz.

| Beispiel | Punkt im unteren Koordinatensystem | Urbild unter R | Exakt geprüfte Aussage |
|---|---|---|---|
| Sr-CSL | `(0,0)` | `(0,0)` | Sr über Sr |
| Ti-CSL | `(11/2,1/2)` | `(11/2,−1/2)` | Ti über Ti; projiziert außerdem apikales O |
| O-CSL | `(3,−5/2)` | `(5/2,−3)` | planar O über planar O, mit gewechseltem Basisplatz |
| non-CSL-Beispiel | `(5/2,1/2)` | `(311/122,5/122)` | unterer Ti-Platz ohne senkrechten oberen Ionenplatz |

![Ideale rationale Σ61-Zelle; ohne Relaxation oder Bindungsberechnung](registry.svg)

Die Vertreter und ihre Koordinaten wurden hier aus dem idealen Gitter
abgeleitet. **Die Quelle gibt keine Tabelle mit vier globalen
Translationsvektoren vor.** Ihre vier lokalen Registrierungen innerhalb
einer Zelle sind keine vier unabhängig verschobenen Bilayer-Experimente.
Das gewählte non-CSL-Beispiel ist auch keine aus Fig. 1 digitalisierte
Atomposition. `registry.svg` zeigt daher eine eigene exakte geometrische
Rekonstruktion, keine Replikation der experimentellen Bilder oder der DFT.
Zweidimensionale Überlagerung bestimmt weder dreidimensionale
Bindungslängen und Koordinationszahlen noch Ladungen oder Bandstrukturen.

## 3. Ein zertifizierter Robustheitsradius des endlichen Riemann-Gases

[Julia, Physica A 203 (1994), 425–436](https://doi.org/10.1016/0378-4371(94)90008-6)
beschreibt ein Riemann-Gas mit bosonischen Oszillatoren, deren Energien
Logarithmen von Primzahlen sind. Wir betrachten eine endliche Auswahl von
Moden `P={2,127,191}`, die Einheitsenergie `E₀`, und

\[
E(a)=E_0 a\cdot\omega,\qquad
\omega=(\ln2,\ln127,\ln191),\quad
a\in\mathbb Z_{\ge0}^3,\quad n=2^{a_1}127^{a_2}191^{a_3}\le X=191^7.
\]

Es wird der volle bosonische Besetzungsraum innerhalb dieses **festen**
Zustandsschnitts verwendet. Insbesondere wird nicht dieselbe Teilchenzahl
für alle Zustände gefordert. Der Vakuumzustand `n=1` gehört dazu.
Während einer Störung bleibt diese anfängliche Zustandsmenge unverändert;
ein neu nach gestörten Energien bestimmter Schnitt wäre eine andere Frage.

Bei unabhängigen Verschiebungen `ω→ω+δ`, gemessen durch `‖δ‖₂`, hat
ein Zustandspaar mit Exponentendifferenz `d` seinen nächsten Gleichstand bei

\[
\delta_*=-{d\cdot\omega\over\|d\|_2^2}d,
\qquad \tau(d)={|d\cdot\omega|\over\|d\|_2}.
\]

Das folgt direkt aus Cauchy–Schwarz und dem erreichten Gleichheitsfall.
Der Abstand zum ersten der endlich vielen Entartungshyperflächen ist

\[
\tau=\min_{a\ne b}\tau(b-a)=1/K_P(X).
\]

Alle 706 Zustände und alle 248.865 ungeordneten Paare werden geprüft.
Der eindeutige Gewinner ist `2^53` gegen `191^7`, also
`d=(-53,0,7)`, `‖d‖₂²=2858`, mit positivem Abstand
`7 ln191−53 ln2≈0,02911342664930771`. Die zertifizierten Grenzen sind

```text
0.00054458065841026962807093704461264
  ≤ τ ≤
0.00054458065841026962807093704461265

K_P(X) ≈ 1836.2752781547229035
```

Die nächstbeste andere Paarschwelle ist strikt größer als
`0,00079407739207334`. Die nächstgelegene Störung ist ungefähr
`δ*=(0,000539892096716, 0, −0,000071306503340)`.
Bei `0,99δ*` bleibt die ganze Zustandsordnung erhalten; bei `δ*` ist
das Gewinnerpaar entartet; bei `1,01δ*` ist es umgekehrt.
Die zugehörigen Paarabstände sind exakt `(1−t)(d·ω)` und werden
als Intervalle ausgegeben. Die Gleichheit bei `t=1` wird durch die
symbolische Projektionsformel bewiesen, nicht durch gerundete Dezimalwerte.

### Warum der Rekord zertifiziert ist

Der Rechner verwendet

\[
\ln{1+z\over1-z}=2\sum_{j=0}^{N-1}{z^{2j+1}\over2j+1}+T_N,
\quad 0\le T_N\le{2z^{2N+1}\over(2N+1)(1-z^2)}.
\]

Eine Zweierpotenzreduktion bringt jeden positiven rationalen Logarithmus
auf `0≤z≤1/3`. Mit 80 Gliedern entstehen exakte rationale Grenzen;
für die drei Moden werden sie nach außen auf ein Ganzzahlraster mit
Nenner `10^60` gerundet. Vorzeichenabhängige Intervalladdition begrenzt
jeden Paarabstand. **Alle ursprünglichen Abstände sind nachweislich
positiv**, und für jeden der 248.864 Konkurrenten wird durch ganzzahlige
Kreuzmultiplikation die obere quadrierte Schwelle des Gewinners mit der
unteren quadrierten Konkurrenzschwelle verglichen. Keine binäre
Gleitkommazahl entscheidet den Rekord. Ganzzahlige Quadratwurzeln und
gerichtete Dezimalrundung liefern die dargestellten äußeren Grenzen.
Die positive Logarithmusreihe mit Restglied folgt derselben Methode wie
im vorhandenen Projektprüfer
`../../primachsenrekord/fixed_basis_grid.py`.

**Geltungsbereich.** Der Gewinner hat 53 beziehungsweise 7 Bosonen;
er wäre in einem gemeinsamen festen Teilchenzahlsektor nicht verfügbar.
Eine gemeinsame positive Energieskalierung verändert keine Reihenfolge.
Die Schwelle ist weder eine Übergangswahrscheinlichkeit noch eine
Lebensdauer oder ein experimentell gemessener Störpegel. Eine gewichtete
Norm `sqrt(δᵀWδ)` mit positiv definitem `W` würde den Paarabstand durch
`|d·ω|/sqrt(dᵀW⁻¹d)` ersetzen; ein anderer Unsicherheitsraum kann einen
anderen Gewinner haben. Für unendliche Zustandsräume wird hier keine
positive globale Schwelle behauptet.

## 4. Chemische Reaktionsrichtung unter Logaktivitätsunsicherheit

Bei festem `T`, festgelegtem Standardzustand und positiven,
dimensionslosen Aktivitäten lautet die thermodynamische Beziehung

\[
D={\Delta_rG\over RT}=\nu\cdot\ln a-\ln K=\ln(Q/K).
\]

Die Vorzeichenkonvention ist Produkt positiv, Edukt negativ;
`D<0` begünstigt die Vorwärts-, `D>0` die Rückreaktion. Grundlage sind
die [IUPAC-Definition der Gleichgewichtskonstante](https://goldbook.iupac.org/terms/view/E02177)
und [der Standardgleichgewichtskonstante](https://goldbook.iupac.org/terms/view/S05915).
Die Aussage betrifft die thermodynamische Triebkraft, nicht unmittelbar
einen gemessenen Stofffluss oder die Reaktionsgeschwindigkeit.

Bei bekanntem `K` ist der euklidische Abstand in den
Logaktivitätskoordinaten zur Gleichgewichtshyperfläche exakt
`|D|/‖ν‖₂`. Im vorliegenden Isomerisierungsbeispiel
`ν=(-1,1)` ist der Nenner `√2`.
Für `K∈[Kmin,Kmax]` und `‖δln a‖₂≤ρ` lautet ein einschließendes Intervall

\[
\left[\ln(Q/K_{max})-\sqrt2\rho,\quad
      \ln(Q/K_{min})+\sqrt2\rho\right].
\]

Eine separate Schranke `|δlnK|≤η` erweitert die Enden entsprechend
um `η`. Bei gewichteten oder korrelierten Fehlern beziehungsweise
Erhaltungszwängen ist die zugängliche Norm beziehungsweise der zugängliche
Unterraum einzusetzen; die euklidische Zahl ist keine universelle
chemische Konstante.

[Tewari, Steckler und Goldberg, JBC 263 (1988), 3664–3669](https://pubmed.ncbi.nlm.nih.gov/3346215/)
geben für `298,15 K` die Werte `K=0,285±0,004` für
`G6P²⁻→F6P²⁻` und `K=0,99±0,05` für `M6P²⁻→F6P²⁻` an.
Die dauerhafte Artikelkennung lautet
[DOI 10.1016/S0021-9258(18)68976-8](https://doi.org/10.1016/S0021-9258(18)68976-8).
Ihr Standardzustand ist die hypothetische ideale Lösung von Einheitsmolalität.
Die Rechnung übernimmt die angegebenen Plusminuswerte ausschließlich als
**Intervallszenario**; eine garantierte Abdeckung oder ein bestimmtes
Konfidenzniveau wird daraus nicht abgeleitet. Die Aktivitätenquotienten
`Q=0,300` beziehungsweise `Q=1,000` sind **von uns gewählte illustrative
Werte**, keine Messdaten dieser Arbeit. Die ionenspezifischen Konstanten
werden auch nicht als biochemisch transformierte scheinbare Konstanten
für einen beliebigen pH-Wert ausgegeben.

| Reaktion und illustratives Q | Radius ρ | Äußeres Intervall für D, gerundet | Ergebnis im K-Szenario |
|---|---:|---|---|
| G6P²⁻→F6P²⁻, Q=0,300 | 0 | `[0,0373557;0,0654279]` | Rückreaktion begünstigt |
| G6P²⁻→F6P²⁻, Q=0,300 | 0,02 | `[0,0090715;0,0937121]` | Rückreaktion sicher begünstigt |
| G6P²⁻→F6P²⁻, Q=0,300 | 0,03 | `[−0,0050707;0,1078543]` | Richtung unbestimmt |
| M6P²⁻→F6P²⁻, Q=1,000 | 0 | `[−0,0392208;0,0618755]` | Bereits K-Unsicherheit umfasst beide Richtungen |

Die nominale G6P-Gleichgewichtsschwelle bei exakt `K=0,285` liegt ungefähr bei
`0,03626983629`; mit dem angegebenen K-Szenario liegt sie bei
`ρ*=ln(0,300/0,289)/√2≈0,02641452998`. Strikte Rückwärtsbegünstigung gilt für
`ρ<ρ*`; bei Gleichheit ist Gleichgewicht erreichbar. Die Dezimalwerte sind
Näherungen, keine gesicherten unteren Störradien. Bei M6P suggeriert der Zentralwert
`K=0,99` eine kleine positive Triebkraft, während das Intervall
`[0,94;1,04]` bereits das Vorzeichen wechseln lässt. Der Rechner verwendet
auch hier rationale Logarithmus- und Quadratwurzelgrenzen. Die vollständigen
sechs Szenarien stehen in `chemical_scenarios.tsv`.

## Dateien und Belegumfang

| Datei | Inhalt |
|---|---|
| `reproduce.py` | Vollständige Offline-Reproduktion und endliche Intervallprüfung |
| `test_reproduce.py` | Zwölf mathematische Gegenprüfungen und bekannte Zeugen |
| `results.json` | Geometrie, Vergleichszusammenfassung, Rekordzertifikat, chemische Szenarien |
| `csl_candidates.tsv` | Alle 319 D4-reduzierten Winkel bis Σ2001; Greedy-Mitgliedschaft |
| `csl_comparison.tsv` | 552 Einzelbewertungen: vier Budgets, drei Verfahren, 46 feste Ziele |
| `csl_summary.tsv` | Anzahlen, mittlere/maximale Fehler, drei Abdeckungsschwellen |
| `riemann_states.tsv` | Alle 706 ganzzahlig erzeugten Zustände mit Exponenten |
| `registry.tsv`, `registry.svg` | Exakte ideale Registrierungsvertreter und eigene Projektion |
| `chemical_scenarios.tsv` | Quellenparameter, hypothetische Q-Werte, Intervallgrenzen |
| `timings.json` | Separate, nicht deterministische Ausführungsdiagnosen |

Die Definitionen und Primärquellen sind bekannt; neu in diesem Paket sind
die expliziten endlichen Vergleiche, die quellennah begrenzten
Rekonstruktionen und die nachprüfbaren Robustheitsrechnungen. Eine neue
Naturgesetzmäßigkeit oder eine experimentelle Bestätigung der
Projektmetrik wird damit nicht beansprucht.

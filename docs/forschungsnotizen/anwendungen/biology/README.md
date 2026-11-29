# Biologische Modelle mit tatsächlich ausgeführter Regelsuche

**Befund:** Das korrigierte Populationsmodell von *Mimulus guttatus* liefert
eine exakt bewiesene minimale Beobachtungsrekurrenz der Ordnung zwei. Der
vorbereitete direkte Rechenweg ist auf beiden festgelegten Abfragefolgen
günstiger. Vier Instanzen zweier veröffentlichter Stoffwechselbeispiele
liefern geprüfte rationale LP-Zeugen; ihre Klassifikation stimmt mit SciPy/HiGHS
überein. Diese Versuche zeigen Anwendung und Nachprüfbarkeit, keinen neuen
biologischen Befund oder Geschwindigkeitsvorsprung.

## Aufrufpfade und Daten

[BiologyStudy.java](BiologyStudy.java) verwendet für die Rekurrenz den vorhandenen
öffentlichen mathematischen Kern `RecurrenceObservationKrylov`, für den direkten
Vergleich `AffineObservationEvaluation.prepareIndexed` und für die LP-Suche
`LinearProgramSdk.search`. Ein eigener Rekurrenz-SDK-Einstieg existiert im
untersuchten Quellstand nicht. Die mathematischen Algorithmen werden nicht im
Consumer nachimplementiert.

[models.json](models.json) enthält Herkunft, Parameter, Reihenfolgen, Änderungen,
Schranken, Anfangszustände und Abfrageindizes. Dezimalzahlen bleiben Zeichenketten
und werden durch `ExactRational.parse` als rationale Zahlen gelesen. Die
ausführliche [Ergebnisdatei](results.json) enthält Quellcommit, Fixture-SHA-256,
Quellmatrizen, Zeugen, Kosten und Wertprüfsummen. Die unabhängige
[Python-Prüfung](verify_biology.py) rekonstruiert die Eingaben mit `Fraction`,
prüft die Zertifikatsbedingungen und iteriert die Populationsmatrix direkt.

## 1. Mimulus: korrigierte Parameter, feste Jahresmatrix

DeMarche, Kay und Angert beschreiben einen jährlichen Übergang zwischen Samen,
Keimlingen und Rosetten. Verwendet wird Eagle Meadows 2012. Die korrigierten
Werte stammen aus **Tabelle 1 des Corrigendums von 2017**: `G=0.469`, `O=614`,
`F=0.64`, `S=0.179`, `R=8.71`. `D=0.534` und der Retentionsfaktor `A=0.00067`
stammen aus den Methoden des Originalartikels. Das Corrigendum ersetzt
fehlerhafte mittlere Vitalraten der ursprünglichen Tabellen. Quellen:
[Originalartikel, Matrix 1 und Methoden](https://demarchelab.weebly.com/uploads/6/0/5/8/60586749/demarche_2016.pdf),
[Corrigendum, Tabelle 1](https://nph.onlinelibrary.wiley.com/doi/10.1111/nph.14768).

Für den Spaltenzustand `z=(Samen, Keimlinge, Rosetten)` gilt `z(n+1)=M z(n)` mit

\[
M=\begin{pmatrix}
D(1-G)&FOA(1-G)&FOA(1-G)\\
DG&FOAG&FOAG\\
0&SR&SR
\end{pmatrix}
=\begin{pmatrix}
141777/500000&10922139/78125000&10922139/78125000\\
125223/500000&9646861/78125000&9646861/78125000\\
0&155909/100000&155909/100000
\end{pmatrix}.
\]

Die Beobachtung `y(n)=w z(n)`, `w=(1,1,1)`, addiert die drei Stufen einschließlich
des Samenbestands. Der Kern findet, ohne die Koeffizienten vorzugeben,

\[
y_{n+2}=\frac{307206847}{156250000}y_{n+1}
-\frac{22104310293}{50000000000}y_n.
\]

Das exportierte Zertifikat bindet Matrix und Beobachtung. Die unabhängige Prüfung
rechnet `wM²=t·wM−d·w` auf allen drei Koordinaten nach. Außerdem ist

\[
wM=(267/500,4555933/2500000,4555933/2500000),\qquad
\det\begin{pmatrix}w_0&w_1\\(wM)_0&(wM)_1\end{pmatrix}
=3220933/2500000\ne0.
\]

Damit sind `w` und `wM` unabhängig: Eine universelle Rekurrenz erster Ordnung
ist ausgeschlossen, die gefundene Ordnung zwei ist minimal. Einzelne spezielle
Anfangszustände dürfen trotzdem eine kürzere Folge ergeben. Die identischen
Spalten für Keimlinge und Rosetten erklären auch fachlich, weshalb eine
Zusammenfassung ihrer Bestände möglich ist.

Die größere Nullstelle von `λ²−tλ+d` beträgt ungefähr `1.7071644679`; das ist
mit dem gerundeten korrigierten Tabellenwert `λ=1.71` vereinbar. Die dort
angegebenen 95%-Intervalle betragen `0.59–3.65`. Dies ist eine Konsistenzkontrolle
der gerundeten Eingaben. Die algebraische Exaktheit beseitigt weder Schätzfehler
noch Umweltschwankungen. Die wiederholte Anwendung derselben 2012-Matrix über
256 Schritte ist eine mathematische Extrapolation einer festen Umgebung,
keine validierte langfristige Populationsprognose.

### Vollständiger Vergleich der abgefragten Pläne

Die vor dem Lauf festgelegten Anfangszustände sind `(1,0,0)`, `(0,1,0)`, `(0,0,1)`
und `(100,20,5)`. `consecutive` fragt `0,…,10` ab; `scattered` fragt
`0,1,2,5,16,32,64,128,256` ab. Beide Verfahren bereiten die Indizes einmal vor
und verwenden ihren Plan für alle vier Starts erneut. Der direkte Plan teilt
Matrixpotenzen und projizierte Beobachtungszeilen. Seine Budgetzählung enthält
auch die Entscheidung, die hier keine skalare Rekurrenz erster Ordnung wählt.

| Abfragefolge | Herleitung + Beweis | Rekurrenz-Indizes + Beweis | Rekurrenz-Abfragen | Rekurrenz gesamt | Direkte Vorbereitung | Direkte Abfragen | Direkt gesamt |
|---|---:|---:|---:|---:|---:|---:|---:|
| 11 aufeinanderfolgende Indizes × 4 Starts | 910 | 711 | 508 | **2.129** | 721 | 452 | **1.173** |
| 9 verstreute Indizes × 4 Starts | 910 | 685 | 436 | **2.031** | 1.346 | 380 | **1.726** |

Alle **80 Werte** stimmen zwischen Java-Rekurrenz, Java-Direktplan und
unabhängiger rationaler Matrixiteration überein. Prüfsummen beziehen sich auf
kanonische rationale Werte in der gespeicherten Indexreihenfolge; sie halten die
Ergebnisdatei klein. Die größte Ausgabebreite beträgt 7.416 Bit und bleibt
unter der internen Grenze von 16.384 Bit. Der Kern prüft auch Zwischenwerte.

Die Zahlen sind die tatsächlich gemeldeten arithmetischen und strukturellen
Arbeitseinheiten dieser APIs. Sie messen weder Bitkomplexität noch Heap-Bytes.
Die gemeinsame JSON- und Modellbildung liegt außerhalb dieser API-Zähler und
wird als eigene Zeit im Ergebnis ausgewiesen. Herleitung, interne unabhängige
Beweisprüfung, Indexvorbereitung und alle Abfragen sind enthalten. Die zusätzliche
Python-Kontrolle ist ein Validierungsschritt, kein Teil des ausführbaren Plans.

**Folgerung:** Die Dimensionsreduktion ist bewiesen, amortisiert sich hier aber
nicht. Eine vorhandene fachliche Zwei-Zustands-Formel wäre eine weitere direkte
Kontrolle; aus diesem Versuch folgt weder ein Vorteil gegenüber dieser Formel
noch gegenüber allen anderen Implementierungen.

## 2. Stoffwechsel: zwei veröffentlichte illustrative Netzwerke

Die Netzwerke sind die von den MONGOOSE-Autoren veröffentlichten **Toy model 1**
und **Toy model 2** in ihrer [fachlichen Erläuterung](https://cb.csail.mit.edu/mongoose/).
Sie sind kleine strukturelle Beispiele, keine Rekonstruktionen eines Organismus.
Die Methode exakter rationaler Stoffwechselanalyse ist bereits Gegenstand von
[Chindelevitch et al. (2014), *Nature Communications* 5:4893](https://pmc.ncbi.nlm.nih.gov/articles/PMC4205847/).
Hier wird keine Neuerfindung exakter FBA beansprucht.

| Netzwerk | Reaktionen in der beibehaltenen Quellenreihenfolge |
|---|---|
| Toy1 | `R0: A[e]→A`; `R1: A→B`; `R2: A→C`; `R3: B→D`; `R4: C→F`; `R5: dD+fF→Biomass`; `ObjR: Biomass→Biomass[e]` |
| Toy2 | `R0: A[e]→A`; `R1: A→B+C`; `R2: B→D+E`; `R3: C→E+F`; `R4: dD+eE+fF→Biomass`; `ObjR: Biomass→Biomass[e]` |

Alle internen Metabolite einschließlich Biomasse werden bilanziert. Externe
Metabolite `A[e]` und `Biomass[e]` sind Reservoirs. Für diesen Versuch werden alle
Reaktionen vorwärtsgerichtet und der Import auf `0≤v(R0)≤10` begrenzt. Die übrigen
Reaktionen besitzen keine endliche obere Schranke. Diese Schranken und die
nachfolgenden konkreten Biomassekoeffizienten sind Festlegungen dieses Versuchs,
keine behaupteten Messwerte aus der Publikation.

Maximiert wird `v(ObjR)` unter `Sv=0` und den Flussgrenzen. Für die Schnittstelle
`max cᵀv` unter `Av≤b` wird jede Bilanz in `Sᵢv≤0` und `−Sᵢv≤0` übersetzt.
Eine Untergrenze wird `−vⱼ≤−lⱼ`, eine endliche Obergrenze `vⱼ≤uⱼ`.
Die LP-Variablen selbst bleiben frei; Nichtnegativität ist ausdrücklich enthalten.
`constraint_order` und `reaction_order` binden sämtliche Zeugenpositionen.

| Fall | Festlegung | Exaktes SDK-Ergebnis | SciPy/HiGHS |
|---|---|---|---|
| `toy1_growth` | `d=f=1` | Optimum **5** | 5 |
| `toy2_growth` | `d=f=1, e=2` | Optimum **10** | 10 |
| `toy2_blocked` | `d=1, e=2, f=11/10` | Optimum **0**, Nullfluss zulässig | 0 |
| `toy2_requested_growth` | vorheriger Fall und `v(ObjR)≥1` | **unzulässig**, Farkas-Zeuge | unzulässig |

Toy1 teilt den Import auf zwei unabhängige Zweige auf. In Toy2 werden die
Vorprodukte gekoppelt erzeugt; das veröffentlichte Strukturkriterium lautet
`d=f` und `e=d+f` für positive Biomasseproduktion. Die geänderte Rezeptur verletzt
es. **Blockiertes Wachstum ist hier zunächst ein zulässiges LP mit Optimum null.**
Erst die zusätzliche positive Wachstumsvorgabe macht das LP widersprüchlich.

### Was die tatsächlichen Zeugen beweisen

Für ein Optimum exportiert das SDK einen Primalvektor `x` und einen Dualvektor `y`.
Der getrennte Python-Prüfer verlangt exakt `Ax≤b`, `y≥0`, `Aᵀy=c` und
`cᵀx=bᵀy`. Für Unzulässigkeit verlangt er `y≥0`, `Aᵀy=0`, `bᵀy<0`.
Die ausgegebenen Farkas-Gewichte sind auf `bᵀy=−1` normiert.

Der blockierte Toy2-Fall besitzt einen besonders kurzen lesbaren Beleg. Sind
`B,C,D,F,Biomass` die entsprechenden Bilanzzeilen, dann ist
`10B−10C+10D−10F−Biomass` gleich der Zeile `v(ObjR)`. Das ergibt
`v(ObjR)≤0`. Mit der ergänzten Zeile `−v(ObjR)≤−1` folgt `0≤−1`.
Die vollständigen Vektoren und Originalmatrizen stehen in [results.json](results.json).

| Fall | Suche einschließlich interner Prüfung | Erneute SDK-Prüfung | Summe |
|---|---:|---:|---:|
| Toy1 Wachstum | 272.798 | 2.771 | 275.569 |
| Toy2 Wachstum | 118.081 | 2.539 | 120.620 |
| Toy2 blockiert | 127.067 | 2.539 | 129.606 |
| Toy2 positive Vorgabe unzulässig | 129.383 | 1.393 | 130.776 |

Diese LP-Arbeitseinheiten gehören zu `CertificateWork` und sind nicht mit den
Rekurrenzzählern oder HiGHS-Iterationen gleichzusetzen. Die Prüfung kostet in
diesen vier Fällen erheblich weniger als die vorherige Suche; daraus folgt
kein Gesamtvorteil gegenüber einem numerischen LP-Löser. Die
[numerischen Vergleichsdaten](scipy-baseline.json) verwenden SciPy 1.17.0,
`linprog(method="highs")`, `−c` für die Minimierung und freie Variablen, weil alle
Schranken bereits in `A,b` enthalten sind. Sie dienen als etablierte unabhängige
Rechenkontrolle; ihre Gleitkommaausgabe ersetzt den rationalen Beweis nicht.
[SciPy-Vertrag](https://docs.scipy.org/doc/scipy/reference/optimize.linprog-highs.html).

Zeiten werden als einzelne diagnostische Durchläufe getrennt erfasst. Java zählt
Modellbildung, Suche mit interner Prüfung und erneute Prüfung; Python zählt die
Konvertierung in Gleitkomma und den HiGHS-Aufruf. Imports, JVM-Start und Kompilierung
sind außerhalb der jeweiligen Kernzeiten. Warmup, Arithmetik und geprüfte
Leistung unterscheiden sich; die Messung rechtfertigt keinen Geschwindigkeitsquotienten.

## Unabhängige Prüfung und Reproduktion

Das Skript [run.sh](run.sh) kompiliert ausschließlich den Consumer und seine
benötigten vorhandenen Java-Quellen, führt beide Anwendungen aus und startet die
unabhängigen Tests. Es benötigt JDK 25, Python mit SciPy sowie Jackson
Annotations 2.22 und Core/Databind 2.22.4 in einem Maven-Verzeichnis. Ein fertiger
Reactor-Build ist nicht erforderlich. Andere vorhandene Jackson-JARs können
über `BIO_JACKSON_CLASSPATH` ausdrücklich angegeben werden; die tatsächlich
geladene Databind-Version wird gespeichert.

```sh
BIO_JAVA_HOME=/path/to/jdk-25 \
BIO_DEPENDENCY_ROOT=/path/to/maven-repository \
bash docs/forschungsnotizen/anwendungen/biology/run.sh
```

Der dokumentierte Lauf verwendete Temurin `25.0.5.1+2-LTS`, Python 3.12.14 und
den mathematischen Quellstand
`2f50f20afea42e0a8a2f7555d52b9ed18f3cd8df`. Der neue Consumer wird zusätzlich mit
`--release 25 -Xlint:all -Werror` gegen die kompilierten Abhängigkeiten geprüft.
Bei der vorherigen Kompilierung der vorhandenen Quellabhängigkeiten bleiben
deren bestehende `serial`-/`try`-Warnungen mit `-Xlint:all,-serial,-try -Werror`
ausgenommen. Das ist eine örtliche Einstellung dieses Forschungsskripts; keine
Änderung am Produkt oder an dessen Buildregeln.

Die zehn Testmethoden prüfen Quellenbindung und ursprüngliche Modellbildung,
alle 80 Werte, die minimale Ordnung, sämtliche gespeicherten Rekurrenzfelder,
Kostenbilanzen, vier LP-Zeugen und den HiGHS-Vergleich. Die angeforderten
Abfrageprofile, Indizes und geordneten Anfangszustände müssen vollständig mit
der Eingabedatei übereinstimmen. Die erneute SDK-Prüfung muss erfolgreich sein;
ihr Status `VERIFIED` wird gespeichert und unabhängig kontrolliert. Geänderte Quellwerte,
negative Dualgewichte und verfälschte Rekurrenzfelder werden verworfen. Eine
zusätzliche Java-Regression ändert nur die Beobachtungsgewichte und prüft, dass
der Consumer tatsächlich diese Quelle verwendet. Die erste Testausführung
scheiterte am fehlenden Java-Ergebnis. Die im Review ergänzten Gegenproben
scheiterten vor ihrer Korrektur gezielt, darunter leere oder unvollständige
Abfragelisten und ein fehlender Nachprüfstatus.

Ressourcenabbruch wird gesondert geprüft: `BUDGET_INCONCLUSIVE` enthält keinen
Rekurrenzwert; `UNAVAILABLE` enthält keinen LP-Zeugen. Beide Zustände lassen die
mathematische Frage offen. Die hier verwendeten vier erfolgreichen LP-Fälle
sind kein Test eines vollständigen Genommodells. Der Gesamt-Reactor und dessen
Maven-Tests wurden für diese auf neue Forschungsdateien begrenzte Änderung
nicht ausgeführt.

# Historische ERBench-Risikodiagnose: translated gegen submitted-joint

Stand: 11. Dezember 2026. **Nachträgliche Ursachenprüfung gespeicherter öffentlicher
Fälle; keine neuen Fits, keine Modelländerungen und keine erneute offizielle
symbolische Bewertung.** Der laufende isolierte Audit wurde nicht gelesen oder
verändert. Die folgenden Zahlen gehören weiterhin zur historischen numerischen
Rekonstruktion, nicht zu einem neuen Benchmarkresultat.

## Ergebnis

`translated` verringert die Zahl extremer Fälle von **58 auf 45**, enthält aber
weiterhin drei verschiedene Risikogruppen: **eine fehlende native Ausgabe,
24 Fälle mit tatsächlich nichtendlichen Vorhersagen und 20 Fälle mit vollständig
endlichen, jedoch extrem falschen Vorhersagen**. Bei `submitted-joint` lauten
diese Zahlen **0 / 31 / 27**. Die historische Summenzahl `nonfinite=25` für
`translated` zählt den fehlenden Vektor konservativ mit. Sie bedeutet nicht,
dass in 25 Fällen nichtendliche Werte beobachtet wurden.

Konkrete Ursachen sind nachweisbar: Logarithmen an null bzw. negativen
Argumenten, negative Wurzelargumente, negative Basen mit nichtganzzahligen
Exponenten, Nennernullstellen und Gleitkommaüberlauf. Zusätzlich verwirft der
native Exp-Modellpfad auch **Unterlauf auf null**. Große vollständig endliche
Fehler können dagegen durch im Training fast unterdrückte Exponentialterme
mit enormen Koeffizienten entstehen. Diese Sachverhalte sind voneinander zu
trennen; sie belegen keine impulsartigen Messausreißer.

## 1. Belastbare Häufigkeiten

Die Untersuchung umfasst dieselben 768 Ziehungen aus 256 syntaktischen
Formelfamilien, mit drei Seeds pro Familie. Pro Arm waren 129.408 externe
Prüfzeilen geplant. Bei `translated` fehlen die 256 Vorhersagen eines Falls.

| Disjunkte Ergebniskategorie | submitted-joint | translated |
|---|---:|---:|
| Fehlender nativer Vektor | 0 | 1 |
| Verfügbarer Vektor mit mindestens einem nichtendlichen Wert | 31 | 24 |
| Vollständig endlicher Vektor, scaled RMSE > 10⁶ | 27 | 20 |
| Vollständig endlicher Vektor, scaled RMSE ≤ 10⁶ | 710 | 723 |
| Summe | 768 | 768 |

Die letzte Zeile vor der Summe bezeichnet **keinen Genauigkeitserfolg**. Der
historische strenge Punkt-für-Punkt-Test besteht nur in 132 bzw. 292 Fällen.

| Weitere beobachtete Größe | submitted-joint | translated |
|---|---:|---:|
| Nichtendliche Einzelvorhersagen | 2.156 | 1.483 |
| Alle Extremfälle einschließlich fehlender Ausgabe | 58 | 45 |
| Nichtendlicher RMSE bei vollständig endlichem Vektor | 0 | 0 |
| Größter endlicher scaled RMSE | 1,0664372005410154 × 10²⁵² | 4,624153238552164 × 10²⁰⁵ |

Alle **1.535 verfügbaren nativen Vektoren** wurden auf die gespeicherten
Nichtendlichkeitszahlen geprüft. Die **1.480 vollständig endlichen Vektoren**
reproduzieren ihren gespeicherten scaled RMSE exakt. Ein unabhängiger zweiter
Durchgang von Agent `outlier_research` kam zu denselben Zahlen.

Die originale Normierung lautet

\[
s=\max(10^{-12},\max_j|y_{\rm train,j}-\operatorname{median}(y_{\rm train})|),
\qquad R=\sqrt{\frac1m\sum_i((\hat y_i-y_i)/s)^2}.
\]

Residuen, Quadrate und Mittel werden im ursprünglichen Wiederherstellungscode
mit `numpy.longdouble` berechnet und erst danach in `float` überführt.
`extreme` bedeutet `R > 10^6` oder nichtendlichen `R`; fehlende Vorhersagen
erhalten konservativ `R=inf`. Der strenge Genauigkeitstest ist separat:
`abs(prediction-target) <= 1e-8 + 1e-6*abs(target)` an allen externen Punkten.

### Paarige Veränderungen

| submitted-joint → translated | Fälle |
|---|---:|
| endlich, nicht extrem → endlich, nicht extrem | 704 |
| endlich, nicht extrem → beobachtet nichtendlich | 5 |
| endlich, nicht extrem → fehlende Ausgabe | 1 |
| endlich, extrem → endlich, extrem | 20 |
| endlich, extrem → endlich, nicht extrem | 6 |
| endlich, extrem → beobachtet nichtendlich | 1 |
| beobachtet nichtendlich → endlich, nicht extrem | 13 |
| beobachtet nichtendlich → beobachtet nichtendlich | 18 |

Damit verschwinden **19 Extremfälle**, während **6 hinzukommen**: fünf mit
beobachteten nichtendlichen Werten und ein fehlender Vektor. Es entsteht kein
neuer vollständig endlicher Extremfall. Bei beobachteter Nichtendlichkeit
allein stehen 13 beseitigte Fällen sechs neu hinzugekommene gegenüber; einer
dieser sechs war zuvor bereits ein vollständig endlicher Extremfall.

Die strengen Genauigkeitsentscheidungen sind 131 gemeinsame Erfolge, 161 Gewinne,
ein Verlust und 475 gemeinsame Misserfolge. Der eine Verlust
`0dec1d80552c81a20f97ac15`, `syneq_2799`, Seed `2026121101`, bleibt endlich und
nicht extrem (`R=4.5121861852417787e-7`). Eine kleine skalierte Gesamtabweichung
garantiert den strengeren Punkt-für-Punkt-Test nicht.

## 2. Fehlende Ausgabe: Prozessursache weiterhin unbekannt

`translated`, `syneq_595`, Seed `2026121102`, ID
`ead4bfe6dd6c821f7beb1021`:

```text
(((-1)*(1/log(x_1)))+((x_0/x_2)*(x_1+x_2)))
```

Der Fit ist als `ok` gespeichert, die native Prozessphase als `error`, die
Ausgabe als `unavailable`. Die exakte Diagnose lautet:

```text
RuntimeError: worker exited with code None
```

Der native Vektor fehlt. Die 256 `invalid_points` sind ein konservativer
Platzhalter; **null nichtendliche Werte wurden beobachtet**. Aus `None` lassen
sich weder OOM noch Timeout, ein bestimmtes Signal oder ein mathematischer
Definitionsfehler ableiten. Die Formel enthält zwar Singularitäten; deren
Vorhandensein erklärt den Prozessabbruch damit noch nicht. Der Baseline-RMSE
des verfügbaren Vektors beträgt `4.3503949259056704e-4`.

## 3. Tatsächlich nachgewiesene arithmetische Fehler

Die Diagnose verwendet einen eingeschränkten AST-Interpreter mit NumPy und
erhält Reihenfolge, Literalwerte und Definitionsgrenzen der gespeicherten
Ausdrücke. Kein `eval`, keine SymPy-Vereinfachung und kein Refit werden benutzt.
Für jede auffällige Teiloperation sind Index, Eingangswerte und zugehörige
native Ausgabe in `results/risk_cases.json` gespeichert.

### Logarithmus an null: neuer Fehler außerhalb des Trainingsbereichs

`translated`, `oeis_828`, Seed `2026121102`, ID
`94cf6e43544e57a2f675b431`:

```text
(((-5.671533123893683E8)+((-8.178717915744888E8)*log(x_0)))+(5.671533233893683E8*x_0))
```

Im Training liegt `x_0` zwischen 1 und 3. Extern gilt bei **11 von 128 Zeilen**
`x_0=0`; `log(0)=-inf`, und die native Ausgabe ist jeweils `+inf`.
Die Fehlerpositionen stimmen vollständig mit der arithmetischen Diagnose und
dem bereits archivierten Exportvektor überein. `submitted-joint` ist im selben
Fall vollständig endlich, mit `R=182.2362718465501`.

Alle fünf neu eingeführten Extremfälle mit beobachteter Nichtendlichkeit
betreffen solche gespeicherten ganzzahligen OEIS-Eingaben an `x_0=0`:

| ID | Aufgabe / Seed | Nichtendlich / Zeilen | Baseline-RMSE |
|---|---|---:|---:|
| `2ce3254df24e1aa0a3c1a2bd` | oeis_652 / 2026121103 | 9 / 64 | 3,22390551748013 |
| `3d33d336232edc8aa5e2810d` | oeis_2528 / 2026121102 | 6 / 64 | 14,25611819763341 |
| `94cf6e43544e57a2f675b431` | oeis_828 / 2026121102 | 11 / 128 | 182,2362718465501 |
| `a345101a2025bdca1f7d7d73` | oeis_2384 / 2026121102 | 5 / 64 | 0,013687755335119435 |
| `ae84f399cafd7c219480b982` | oeis_2520 / 2026121101 | 49 / 128 | 6,361385211510822 |

Der sechste neue Nichtendlichkeitsfall `829a8ff1a01b5d2b7c5a5d65`,
`oeis_1415`, Seed `2026121101`, enthält `sqrt(log(x_0))`. Seine **51 von 128**
NaNs beginnen ebenfalls bei `log(0)`; eine negative **endliche** Wurzeleingabe
ist hier nicht die erste Ursache. Die Baseline war bereits extrem, aber endlich
(`R=1.0664372005410154e252`). Das bloße Vorkommen von `sqrt` rechtfertigt also
keine pauschale Wurzelfehler-Klassifikation.

### Negatives Logarithmusargument

`translated`, `syneq_349`, Seed `2026121101`, ID
`680c48e3bb0ccb99202d1520`:

```text
((0.161260115096768*exp((log(x_1)-x_1)))/x_0)
```

`x_1` liegt im Training zwischen 360,495 und 495,951. An externen
Koordinaten ist `x_1` negativ, beispielsweise `-527.0752938137664`.
**64 von 64** nativen Ausgaben sind NaN; `log(x_1)` ist an exakt diesen
Punkten außerhalb seines reellen Definitionsbereichs. Die algebraische
Umformung `exp(log(x_1)) → x_1` würde diese Definitionsgrenze verändern und
wurde deshalb nicht vorgenommen.

### Negative Wurzeleingabe

`translated`, `syneq_1755`, Seed `2026121102`, ID
`8fb4067b0504129c7e5c4e22`, hat die Form `19.727763734633204*sqrt(P/Q)`;
der vollständige Ausdruck steht im maschinenlesbaren Fallnachweis.
An der gespeicherten Zeile 3 ist

```text
x = [1.3119914332122038, 861.5966179292778, -1.2524727200977626]
P/Q = -16.864638405591215
```

**48 von 192** nativen NaNs stimmen exakt mit negativen endlichen
Wurzelargumenten überein. Ein Nennerpol an diesen Punkten ist damit nicht
nachgewiesen; der beobachtete Fehler ist die negative Wurzeleingabe.

### Nichtganzzahlige Potenzen negativer Basen

`translated`, `syneq_4749`, Seed `2026121102`, ID
`50fc7953267d17f18cf119dc`:

```text
1.0037804408037638*x_0**(-9.256286594319955E-5)*x_1**(1.4999407733355745)*(-(x_2+0.057416460410195214))**(0.999605143428617)
```

Im Training ist `x_0>0` und `x_2<0`. Extern sind zwei jeweils 96 Zeilen
umfassende Gruppen betroffen: negatives `x_0` mit Exponent
`-9.256286594319955e-5` oder negative Basis `-(x_2+0.057416460410195214)`
mit Exponent `0.999605143428617`. Zusammen erklären sie **192 von 192**
native NaNs. Die Exponenten sind nicht exakt null bzw. eins; diese Nähe
berechtigt nicht dazu, ihre Definitionsbereiche nachträglich zu ändern.

### Nennernullstellen und singuläre Schreibweisen

`translated`, `oeis_652`, Seed `2026121103`, ID
`2ce3254df24e1aa0a3c1a2bd`, enthält neben `log(x_0)` den Summanden
`(-2.8968437812357746E10)*(1/x_0)`. An neun externen Zeilen ist `x_0=0`:
Es liegen echte Nullnenner und eine Logarithmussingularität vor. Der Vektor
enthält dort NaNs; beide Mechanismen wirken gleichzeitig.

Im Fall `a345101a2025bdca1f7d7d73` treten zusätzlich `x_0/tanh(x_0)` und
`log(x_0)/x_0` auf. An den fünf Zeilen mit `x_0=0` sind deshalb neben `1/x_0`
auch `0/0` und ein nichtendliches Zwischenresultat vorhanden. Eine rechnerische
Nullnennerdiagnose ist nicht automatisch der Nachweis eines nichthebbaren
Pols jeder Teilfunktion: `x/tanh(x)` hat beispielsweise einen endlichen
Grenzwert, ist in der gespeicherten Schreibweise bei null jedoch undefiniert.

### Exp-Überlauf

`translated`, `oeis_1765`, Seed `2026121103`, ID
`668441cfde6c1df74d3d28ce`:

```text
exp(-4.1784860477155125E8+(0.6931691925305391)*x_0+(-2202.1394294539045)*x_0*exp(-Abs(x_0))+(28510.537846045343)*exp(-x_0)+(4.178486081722616E8)*tanh(x_0)+(3.772619981042145E43)*exp(-x_0**2))
```

Das Training umfasst `x_0=10…21`, die externe Matrix `4…27`. Bei `x_0=4`
beträgt das äußere Exp-Argument `4.245524487159458e36`. **32 von 64**
nativen NaNs entsprechen exakt nicht darstellbaren Exp-Ergebnissen in
binary64. Das ist ein arithmetischer Überlauf, keine Aussage, dass die reelle
Exponentialfunktion mathematisch undefiniert wäre.

## 4. Native Exp-Schutzregeln erklären weitere NaNs

Die historischen Quellen enthalten in `OuterFunctionSearch`:

```java
double value = Math.exp(x);
return value > 0 && Double.isFinite(value) ? value : Double.NaN;
```

Die umgebende `evaluate`-Methode verwirft zusätzlich nichtendliche innere
Vorhersagen. Die Datei hat in beiden eingefrorenen Implementierungen SHA-256
`df4c6b8d4fa057b3779b8e74afbd8dd3663c0843c2fc8c55b836e10e09b404a1`.
Die zur Diagnose gelesene Kopie wurde gegen beide ursprünglichen Bindungen
geprüft und unter `guards/OuterFunctionSearch.java` erhalten.

Damit führen auch `exp`-Unterläufe auf null zu nativen NaNs. Außerdem kann die
wörtliche Ausdrucksauswertung `exp(-inf)=0` liefern, während der native
Modellpfad bereits das nichtendliche innere Ergebnis verwirft. Die Diagnose
stellt deshalb keine allgemeine Gleichheit von Ausdruck und nativer Funktion
her und erzeugt keine neue Export-Erfolgsentscheidung.

| translated-ID | Familie | Nichtendliches inneres Ergebnis | Exp-Unterlauf bei endlichem Argument | Exp-Überlauf bei endlichem Argument | Native NaNs |
|---|---|---:|---:|---:|---:|
| `49367c971caba58f42255216` | residual_recalibration | 0 | 18 | 31 | 49 |
| `4a8d9d3b42c14a2ab77c03bc` | negative_exp_forward | 0 | 64 | 0 | 64 |
| `54d2d790540e8d4b96360120` | exp_forward | 3 | 0 | 0 | 3 |
| `80015183d916efe7b628004b` | negative_exp_forward | 0 | 64 | 0 | 64 |
| `9139b30cfc6043352600f588` | exp_forward | 128 | 128 | 0 | 256 |
| `e0f12d2e248193fa66d5bca8` | negative_exp_forward | 118 | 74 | 0 | 192 |

Die Schutzprädikate reproduzieren in allen sechs Fällen **jede native
Fehlerposition**. Fünf Familien sind durch die ausgewählten eingefrorenen
Portfoliozeilen direkt als `exp_forward` bzw. `negative_exp_forward`
identifiziert. Für `residual_recalibration` ist die Übereinstimmung eine
quellengestützte Erklärung; die gespeicherte Familienbezeichnung allein
beweist nicht, welche ursprüngliche Basis-Closure erhalten blieb. Ein
Operatortrace dieser Closure wurde nicht gespeichert.

Beispiel: `translated`, `syneq_3871`, Seed `2026121103`, ID
`4a8d9d3b42c14a2ab77c03bc`. Bei
`x=[3.5582838678920603,10.721418374556325]` ist das äußere Exp-Argument
`-4605214525.032531`; die wörtliche Exp-Operation ergibt null, der gespeicherte
native Wert ist NaN. Alle 64 Zeilen werden auf diese Weise verworfen.

Vor Einbezug dieser Schutzregel stimmen die Masken der wörtlichen
Ausdrucksrechnung nur bei **18/24 translated-** und **26/31 submitted-joint-**
Nichtendlichkeitsfällen vollständig überein. Dies ist ein konkreter Grund,
warum die Ausdrucksform allein keine vollständige native Ursachenanalyse
ersetzt. Die bereits gespeicherten Exportvektoren stimmen überall, wo sie
für diese geprüften Fälle vorliegen, mit der wörtlichen Diagnosemaske überein.
Diese Aussage betrifft ausschließlich die endlich/nichtendlich-Maske,
keine bitweise Gleichheit endlicher Werte.

## 5. Hohe Fehler trotz ausschließlich endlicher Vorhersagen

### Im Training unterdrückter Term, außerhalb enorm

`translated`, `syneq_3310`, Seed `2026121103`, ID
`d38a5b0c19addc21c4c58c8e`:

```text
(1.0854652259476578E208)*x_1*exp(-Abs(x_0))
```

Dies ist ein Summand der gespeicherten Formel. Im Training liegt `x_0`
zwischen 483,793 und 730,839; der Betrag dieses Summanden bleibt höchstens
**2,8245437690592294**. Die externe Matrix enthält dagegen
`x_0=1.010103861229041e-10`. An der schlechtesten Zeile sind
`x_1=-607.9155620402162` und die native Vorhersage
**−6,598712028404268 × 10²¹⁰**, gegenüber gespeichertem Ziel
`1.0079390564470987`. Der Termwert stimmt an dieser Zeile mit der riesigen
nativen Vorhersage überein; andere additive Terme liegen dort im Bereich
weniger Zehner. **Alle 192 Vorhersagen bleiben endlich**;
`R=4.624153238552164e205`.

Ein zweiter Fall, `syneq_2210`, Seed `2026121103`, ID
`35f294828e1015676db8d537`, enthält
`3.2549201176077678E212*x_1*exp(-Abs(x_2))`. Sein Betrag beträgt im Training
höchstens **0,25405749033410474**, extern bis **7,447749462931119 × 10²⁰⁰**.
Alle 256 Vorhersagen sind endlich; `R=5.8666414125133815e196`.

Die geringe Trainingswirkung und die enorme externe Wirkung sind gemessen.
Warum der Fit solche Koeffizienten zuließ – etwa Konditionierung, konkurrierende
Basen oder die Auswahlregel – ist durch diese Vektoren allein nicht bewiesen.
Eine bloße Koeffizientenschwelle wäre wegen wechselnder Merkmalseinheiten
auch noch keine begründete Produktionslösung.

### Degeneriertes Training und Normierung am Skalenboden

`translated`, `oeis_2528`, Seed `2026121101`, ID
`c3cbeaca557d69f5ef38fb98`, wählt die konstante Formel
`1.0339029400000027E8`. Alle Trainingskoordinaten beider Merkmale sind 9,
alle Trainingsziele `103390294.0`; deshalb greift der Skalenboden `s=1e-12`.
Extern liegen die Merkmale zwischen 2 und 17. Der rohe RMSE beträgt
`3.7093677382827387e9`, der skalierte Wert daher `3.7093677382827387e21`.
Kein nichtendlicher Wert und kein Exp-Überlauf ist beteiligt. Bei derartigen
identischen Trainingskoordinaten lässt sich das Verhalten außerhalb des
beobachteten Punktes aus den Trainingswerten allein nicht bestimmen.

Die übrigen vollständig endlichen Extremfälle sind im Fallnachweis enthalten.
Für sie wird hier keine pauschale gemeinsame Lernursache behauptet.

## 6. Was offen bleibt und was als Nächstes untersucht werden sollte

1. **Fehlerherkunft im nativen Evaluator dokumentieren.** Eine separate
   Produktionsuntersuchung sollte Definitionsverletzung, Überlauf, Unterlauf,
   Schutzregel und fehlende Ausgabe unterscheiden. Für die Beispiele mit
   Exp-Schutzregel sind generische konstruierte Grenzfälle ausreichend; weder
   Aufgabenkennung noch Sollformel muss in die Auswahl gelangen. Eine Änderung
   des Schutzvertrags wäre eine neue Produktentscheidung mit eigener Prüfung,
   keine nachträgliche Korrektur historischer Ergebnisse.
2. **Trainingsbasierte Identifizierbarkeit und numerische Konditionierung prüfen.**
   Einheitenrobuste Basisnormierung, Rang/Konditionierung, nahezu konstante
   Spalten und ihre Kombination mit großen Koeffizienten sind begründete
   Untersuchungsgegenstände. Diese Diagnose beweist noch nicht, welche
   Maßnahme die zukünftige Auswahl verbessert.
3. **Definitionsbereiche ohne fremde Zielwerte prüfen.** Wenn ein Aufrufer einen
   gültigen Eingabebereich vorgibt, können vordefinierte Domänenprüfungen an
   Logarithmen, Wurzeln, Potenzen und Nennern entwickelt werden. Aus reinem
   Training ist der spätere Eingabebereich nicht automatisch bekannt. Kein
   Kandidat darf anhand der hier eingesehenen externen Zielwerte nachgewählt
   werden; zusätzlicher Prüfaufwand muss im Budget erfasst werden.
4. **Neue Bestätigung separat halten.** Diese öffentlichen historischen Fälle
   sind jetzt Entwicklungswissen. Sie eignen sich für Regressionstests, nicht
   als unbeeinflusste Bestätigung einer darauf abgestimmten Änderung. Die
   laufende Auswertung und bereits eingefrorene Bestätigungsregeln bleiben
   unverändert. Eine spätere Produktänderung braucht eine vorab festgelegte
   Prüfung auf getrennten Fällen.

Die Studie konfigurierte keine zusätzlich erzeugte Messrauschkomponente.
Die ursprüngliche Upstream-Ersetzung nichtendlicher Zielwerte und ihre Zahl
bleiben jedoch gesondert zu beurteilen; diese Diagnose rekonstruiert keine
fehlenden Ersetzungsprotokolle. Sie belegt keine allgemeine Rauschfreiheit
und keinen Nutzen eines Ausreißerfilters.

### Grenze des getrennten offiziellen symbolischen Tests

Der unveränderte Autorencode `utils.py::is_const_symbolic` besitzt einen
internen Kindprozess mit standardmäßig zwei Sekunden Zeitbudget und gibt
bei dieser Zeitüberschreitung `False` zurück. Ein regulär zurückgegebenes
`recovery=0` bedeutet daher **„offizieller Recovery-Test nicht erfolgreich“**,
keinen mathematischen Gegenbeweis. Diese internen Zeitüberschreitungen lassen
sich rückblickend ohne neue Instrumentierung nicht von anderem `False`
unterscheiden. Aussagen über `UNKNOWN` bei Zeitüberschreitungen dürfen sich
nur auf vom neuen Supervisor/Wrapper erkannte bzw. aufgeworfene Ausfälle
beziehen. Hier wurde weder der laufende Audit geändert noch ein symbolischer
Test wiederholt oder ein offizielles Ergebnis umgedeutet.

## 7. Quellen, Bindungen und Wiederholung

Quellwurzel:
`/tmp/regelsuche-resume-evidence-f3ac/restored/erbench-prequalification-20261211`.
Die Hauptdiagnose bindet **3.177 gelesene Dateien** einschließlich Inventar;
jede verwendete Archivdatei wird an `MEMBERS.tsv` und, soweit vorhanden,
zusätzlich an ihren Phasenhash gebunden. Die 11 zusätzlichen ausgewählten
Portfoliozeilen für die abweichenden nativen Masken werden direkt aus dem
erhaltenen Archiv gelesen und gegen beide ursprünglichen Hashbindungen geprüft.

| Quelle | SHA-256 |
|---|---|
| results/numerical-scores.tsv | `b25940b34fe53fe2bee3d9a25a2ba031354866251e790a223deac4c72c082d1d` |
| results/numerical-summary.json | `4b9272d83b5fb3211ed6c79e021de9183e426184edcd4042baa0a2dfbe48b146` |
| study/translated.tsv | `5cbe4f42ddcbbba0b82c8c15558000f108a345954307444f0084abf21275ae83` |
| study/submitted-joint.tsv | `8b5e2c777ee8e731757044076dc64012cdc80d6859d2c3425f9cd913f588cef5` |
| study/panel/scoring/manifest.json | `fab1b272a6843426f105289af39af24785b9fe3a24dc2d23172e528ed29fe8bc` |
| source/source-freeze.json | `a3407a84c297d567f54ef8be39e9ace8f98f5c86479c8cbf2ca7a39cfc0f8ca8` |

Artefakte im Diagnoseordner:

- `diagnose.py`: reproduzierbare Zählung, native Vektorkontrolle, arithmetische
  Teiloperationszeugen und endliche Extremfälle; fünf konstruierte
  Funktionskontrollen laufen vor der Analyse.
- `results/summary.json`: Zählungen und paarige Übergänge. Seine
  `witnessed_operation_case_counts_nonexclusive` beziehen sich ausdrücklich auf
  den Schnitt nativer Fehlerpositionen mit **auch am wörtlichen Ausdrucksende**
  nichtendlichen Positionen. Intern nichtendliche, später zu null werdende
  Ausdrücke sind erst im separaten Schutznachweis berücksichtigt.
- `results/risk_cases.json`: vollständige Formeln, Task/Seed/Arm/ID,
  Eingabebereiche, Fehlerwerte, Teiloperationen und dominante additive Terme.
- `diagnose_guards.py`, `guards/guard_findings.json`: ursprüngliche
  Portfolio-Familien, gepinnte native Exp-Regel und exakte Schutzmasken.
- `results/source_files.json`, `guards/source_files.json` und die jeweiligen
  `receipt.json`: Eingabe-, Skript- und Ausgabehashes sowie Runtimeversionen.

Beispielbefehle mit jeweils frischem Ausgabeordner:

```bash
python -B /home/agent/regelsuche-risk-diagnosis-f3ac/diagnose.py \
  --source /tmp/regelsuche-resume-evidence-f3ac/restored/erbench-prequalification-20261211 \
  --output /home/agent/regelsuche-risk-diagnosis-f3ac/reproduction

python -B /home/agent/regelsuche-risk-diagnosis-f3ac/diagnose_guards.py \
  --source /tmp/regelsuche-resume-evidence-f3ac/restored/erbench-prequalification-20261211 \
  --archive /tmp/regelsuche-resume-evidence-f3ac/erbench-prequalification-20261211-audit.tar.gz \
  --diagnosis /home/agent/regelsuche-risk-diagnosis-f3ac/reproduction \
  --implementation-root /tmp/regelsuche-resume-intake-f3ac \
  --output /home/agent/regelsuche-risk-diagnosis-f3ac/reproduction-guards
```

Alle Schreibzugriffe dieser Untersuchung bleiben im eigenen Diagnoseordner.
Keine fremden Worktrees, historischen Dateien oder Remote-Ziele wurden verändert.

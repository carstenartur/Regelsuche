# Vollanpassung auf 59 weiteren Datensätzen

In 51 Reihen sinkt der Fehler gegenüber dem bisherigen Suchplan von [#1864](https://github.com/carstenartur/Regelsuche/pull/1864), in acht bleibt er innerhalb der Toleranz gleich. Alle vorherigen Siegerausdrücke erscheinen auch im neuen Archiv. Bei höchstens so vielen Operationen wie der jeweilige bisherige Sieger bleiben 42 Verbesserungen und 17 Gleichstände. Das gilt für die 6.041 bekannten Messpunkte. Aussagen über unbekannte Antworten oder Kausalität lassen sich daraus nicht ableiten.

## Ausführbarer Plan

```java
var flow = SearchFlow.parse("""
        fit all 37000
        adaptive 12500
        refit 1000
        combine 3000
        expand 7000
        structure 5500
        learned 7000
        symbolic 10000
        """);
var trace = new SearchTrace();
var leaders = trace.run(() -> flow.fit(x, y));
var winner = leaders.bestKnown().orElseThrow();
```

Der gemeinsame CPU-Rahmen begrenzt die Summe der Stufen. Die Einzelzeiten sind Obergrenzen. Die drei zusätzlichen Schritte sind im beschreibenden Modus einzeln auswählbar. Bestehende Pläne und die Prognose bleiben unverändert.

- **refit** passt die aktiven Terme jedes adaptiven Rezepts mit QR ohne Strafterm neu an. Die frühere Formel bleibt im Archiv.
- **combine** nutzt die Vereinigung dieser Terme. Die Vorwärtsauswahl bewertet den zusätzlichen Rückgang der Fehlerquadratsumme nach orthogonaler Projektion. Die Koeffizienten werden an Prüfpunkten aus den ursprünglichen Termen neu bestimmt.
- **expand** durchsucht Produkte und Potenzen bis Grad fünf, bei höchstens zwei Merkmalen bis Grad zehn. Es gelten höchstens 3.000 Terme und vier Millionen Spaltenwerte. Liegen adaptive Terme vor, folgt eine zweite Auswahl aus der gemeinsamen Menge. Die Vorwärtsauswahl ist auf 96 Terme und weniger als die Stichprobengröße beschränkt.

Die ersten zwei Schritte benötigen adaptive als Quelle. Bei der Isolation über `only` bleibt die erforderliche oder zuvor benutzte Quelle erhalten. Diese Ablaufbeschreibung ist die Sprache von SearchFlow. Die Lean-ähnliche Syntax für Regeldateien in RuleFileParser und die Formelbäume von ScientificFormula sind separate Darstellungen.

## Vergleich

Pro Reihe wurden alle Verfahren neu gerechnet. Gezeigt sind Siege, Gleichstände und Niederlagen von Regelsuche. Der explizite Vergleich wählt pro Reihe das beste Ergebnis von Polynomregression, Ridge, dünn besetzter Regression und genetischer Programmierung. Bei fester Größe wird auf beiden Seiten das jeweilige Archiv nachträglich begrenzt. Die Toleranz ist 10⁻⁸ der Populationsstandardabweichung des Zielwerts.

| Vergleich | Besser | Gleich | Schlechter |
|---|---:|---:|---:|
| Bisher gegen explizite Referenzen | 10 | 5 | 44 |
| Neu gegen explizite Referenzen | 31 | 25 | 3 |
| Neu, höchstens 30 Operationen | 26 | 5 | 28 |
| Neu, höchstens 100 Operationen | 26 | 13 | 20 |
| Neu, höchstens 300 Operationen | 32 | 24 | 3 |
| Neu, höchstens 500 Operationen | 35 | 24 | 0 |
| Neu gegen sieben Baum- und Kernelmodelle | 3 | 31 | 25 |
| Neu gegen das beste aller elf Verfahren | 1 | 33 | 25 |

Das letzte Ergebnis ist ein nachträgliches Minimum. Die sieben weiteren Verfahren sind Extra Trees, Random Forest, Histogram Gradient Boosting, RBF-Kernelridge, XGBoost, CatBoost und LightGBM. Deren Knoten oder Stützstellen sind keine vergleichbaren Formeloperationen. 20 der 25 überlegenen Modelle erreichen bereits die Fehleruntergrenze aus den Mittelwerten je identischer Eingabe. In fünf Fällen bleiben beide darüber. Keine Erklärung der einzelnen internen Baumentscheidungen wird daraus abgeleitet.

**Einfachheit.** Die genauesten Formeln werden gegenüber dem bisherigen Plan 14-mal kürzer, viermal gleich lang und 41-mal länger. Der Median steigt von 104 auf 177 Operationen. Die expliziten Referenzsieger benötigen im Median 73. Bei gemeinsamem Fehlerziel (schlechteres der beiden Minima plus Toleranz) benötigen die jeweils kürzesten passenden Formeln 94 gegenüber 59 Operationen im Median. Werden identische Teilbäume nur einmal gerechnet, liegen beide Mediane bei 54. Bei 500 gemeinsam genutzten Operationen ergibt sich 33/25/1, bei 300 dagegen 34/25/0. Das Ergebnis hängt von der Zählweise ab.

## Diagnose

Alle 24.784 Archivaufnahmen haben eine kontrollierte Abschlussentscheidung. Alle 8.405 gelernten und 3.729 symbolischen Einträge wurden übernommen. Keine Stufe meldete einen Zeitabbruch. Die drei zusätzlichen Gruppen erreichen in der Reihenfolge refit, combine, expand bei 11, 12 und 18 der 44 bisherigen Niederlagen erstmals mindestens Gleichstand. Dies ist ein kumulativer Vergleich. Er beweist nicht, dass nur diese Operation das Ergebnis erreichen kann.

Die Protokolle enthalten nun unter anderem Eltern der Neuanpassungen, projizierte Fehlerabnahmen, Spalten ohne Variation, Größen- und Bereichsablehnungen. Über `trace.examine(reference, x, y)` lässt sich nachträglich ein bekannter Ausdruck prüfen, ohne ihn zum Sucharchiv hinzuzufügen. WitnessProbe spielt die besten Referenzen getrennt in Java nach. Alle 59 reproduzieren ihre RMSE innerhalb der Toleranz. Der externe Test nutzt eine leere Trace-Instanz und prüft hier die Zulassung, keine historische Gleichheit von Bäumen.

| Verbleibende Niederlage | RMSE bisher | Neu | Referenz | Knoten der Referenz | Referenz-RMSE bei maximal 500 Operationen |
|---|---:|---:|---:|---:|---:|
| Boston | 3,1325 | 2,2258 | 0,6042 | 9.491 | 2,7527 |
| birthwt | 528,4354 | 368,6499 | 294,3147 | 17.123 | 487,3360 |
| survey | 6,6738 | 4,0753 | 3,1631 | 2.211 | 5,6473 |

Alle drei ausgeschriebenen Referenzpolynome überschreiten die Grenze von 1.024 Baumknoten der adaptiven und neuen Termstufen. Damit ist eine konkrete Hürde belegt. Es ist offen, ob eine kompaktere äquivalente Darstellung existiert oder die Suche bei aufgehobener Grenze gerade diese Koeffizienten gefunden hätte. Für nie gebildete Ausdrücke gibt es keine einzelne Verwerfungsentscheidung.

## Daten, Budget und Wiederholung

59 weitere Tabellen aus [Rdatasets](https://github.com/vincentarelbundock/Rdatasets) mit jeweils einem Ziel, ohne Namensüberschneidung mit den vorherigen 41 Reihen. Die [Variablen](manifest) wurden vor den Läufen festgelegt. Fehlende Werte der gewählten Spalten werden entfernt, Textkategorien mit einer weggelassenen Referenzstufe kodiert. Das Spektrum enthält Labor-, Zeit-, Sozial- und technische Daten. Kleine Stichproben und wiederholte Beobachtungen zählen mit. Es handelt sich nicht um 59 statistisch unabhängige technische Anlagen. Eingangsdaten werden per SHA-256 geprüft.

Je Reihe und Java-Variante eine JVM unter JDK 25 mit einem zugewiesenen Kern, Serial GC und 710 MiB Heap. 37 CPU-Sekunden kooperative Suchfrist und 45 Sekunden Gesamtbudget, nachträglich kontrolliert. Höchster gemessener Verbrauch inklusive JVM und Export bisher 13,67 s, neu 15,92 s. Die elf Referenzverfahren benötigten zusammen pro Reihe höchstens 20,93 CPU-Sekunden, gemessen in der jeweiligen Anpassung einschließlich Kandidatenbewertung ohne Python-Start und Eingabeimport. Sie liefen mit einem Thread je Verfahren. Die Zeitwerte belegen die Einhaltung des Budgets für die Suche, keinen Geschwindigkeitsvorteil. Parallele Arbeiter führten unterschiedliche Reihen aus.

- [Einzelwerte und Ereignisse](details.csv), [Stufenbeiträge](attribution.csv), [Größenvergleich](simple.csv), [weitere Modelle](models.csv). Plus steht für einen Vorteil von Regelsuche, Minus für einen Nachteil.
- Zur Nachrechnung im entpackten Messordner mit den gespeicherten Archiven `PYTHONPATH="$P/..:$P" python3 "$P/audit.py"` ausführen. P ist der absolute Pfad dieses Verzeichnisses. Die Programme simple.py, attribution.py und models.py lesen dieselben Daten.
- Für neue Läufe die CSV-Quelldateien unter raw mit Namen Paket_Tabelle.csv in einen frischen Messordner legen. Die Quelldateien stammen aus csv/Paket/Tabelle.csv. OLD_CP und NEW_CP sind absolute Klassenpfade des jeweiligen kompilierten Projekts aus den Modulen core, measurement-core, egraph, search, validation und math-algorithms. Unter Linux mit den [Python-Abhängigkeiten](versions.md) und JDK 25 dort `bash "$P/reproduce.sh"` ausführen. Der Ausgangsstand ist abdfe91a2a35b26c98d6fa86247c92bbc3209106. CPU-Zeitgrenzen können bei Wiederholung an anderen Stellen greifen.

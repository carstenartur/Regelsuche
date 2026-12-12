# Exakte Folgenprognosen auf TM-OEIS und Programme für LODA

## TM-OEIS

Die Auswertung verwendet alle 10.000 Zeilen der [von den Autoren des Diofantos-Vergleichs bereitgestellten Datei](https://github.com/B0Gec/Diofantos/blob/f4811522bf85a2ab841a0424c75d7ab5d201ced9/julia/urb-and-dasco/OEIS_easy.txt). Das Programm prüft deren SHA-256. Der Java-Prozess erhält ausschließlich einen anonymen Schlüssel, den Startindex 0 und 15 oder 25 Werte. Er berechnet die Prognosen für einen und zehn Schritte unabhängig. Erst nachdem er die vollständige Datei geschlossen hat, liest die Auswertung die Antworten. Alle 10.000 Folgen gehen in jede Quote ein. Vier der sichtbaren Werte bleiben bei der Anpassung eines Generators für dessen Binnenprüfung reserviert.

Die polynomiale Rekurrenz behält Vorrang. Ohne ausführbare Rekurrenz müssen die erfolgreich prognostizierenden Generatoren übereinstimmen. Die Vergleichsspalte „Bisher“ wendet diese Auswahl auf denselben Lauf ohne Restklassenmodelle an. „Erweitert“ berücksichtigt zusätzlich Modelle mit zwei bis vier Restklassen. In jeder Zelle stehen richtige, falsche und unterlassene Prognosen.

| Sichtbar → vorhergesagt | Polynomiale Rekurrenz | Bisher | Erweitert |
| --- | ---: | ---: | ---: |
| 15 → 1 | 1.405 / 81 / 8.514 | 1.478 / 84 / 8.438 | 1.510 / 84 / 8.406 |
| 15 → 10 | 1.132 / 349 / 8.519 | 1.196 / 361 / 8.443 | 1.223 / 366 / 8.411 |
| 25 → 1 | 1.204 / 12 / 8.784 | 1.292 / 14 / 8.694 | 1.862 / 15 / 8.123 |
| 25 → 10 | 1.125 / 91 / 8.784 | 1.204 / 102 / 8.694 | 1.764 / 112 / 8.124 |

Bei 25 → 10 werden 560 frühere Enthaltungen zu Treffern und elf zu Fehlprognosen. Eine frühere Fehlprognose wird zur Enthaltung. Unter den 1.876 abgegebenen Prognosen sind 112 (5,97 %) falsch. Die vollständige Trefferquote beträgt 17,64 % gegenüber zuvor 12,04 %. Auf derselben Sammlung berichtet die Literatur für symbolische Vorhersagen von MoadeeB 26,8 %, Diofantos 26,2 % und TM-OEIS 21,3 %. Das sind veröffentlichte Vergleichszahlen mit anderen Suchbudgets. [Studie, Tabelle 7](https://doi.org/10.1007/s10994-026-07112-z) · [Ursprünglicher Benchmark](https://proceedings.mlr.press/v162/d-ascoli22a.html)

Der Zufallsversuch erzeugt 10.000 unabhängige Bitfolgen mit Python-Seed 20261206. Beide Präfixlängen verwenden pro Fall dieselben 35 Bits. Bei 15 → 10 verschiebt sich die Zahl falscher Prognosen von 284 auf 294, bei 25 → 10 von eins auf drei. In beiden Situationen erzielen sämtliche Verfahren null vollständige Treffer. [Alle Zähler und Paarwechsel](scores.json)

Der [Versuch zu verzögert gültigen linearen Rekurrenzen](delayed-recurrences.md) erweitert den regulären SDK-Pfad und vergleicht alle bisherigen Prognosearme auf denselben Daten.

Der [direkte Vergleich mit Diofantos](paired-diofantos/README.md) misst die strenge ganzzahlige Zehnerprognose bei gleichen Zeitlimits und dokumentiert zwei Gegenbeispiele jenseits dieses Horizonts.

## LODA-Programme

`SequenceDiscovery.Result.lodaProgram()` übersetzt die gefundene polynomiale Rekurrenz mit minimaler Initialisierung. Das SDK prüft zuerst, ob sie jedes beobachtete Glied aus ihren Vorgängern erzeugen kann. So scheiden Operatoren mit singulären Zwischenindizes aus. `LodaRecurrences.export` unterstützt Laufindex, festen ganzzahligen Parameter und beliebige gefundene Ordnung. Das Programm stoppt bei nichtganzzahliger oder singulärer Division. Ein gelerntes Restklassenmodell stellt seinen Export über `SequenceGenerators.Model.lodaProgram()` bereit. Beide Programme enthalten ausschließlich Koeffizienten, Anfangswerte und ausführbare Operationen.

Der lokale Prüfer liest die Schutz- und Ausschlusslisten sowie bestehende Programme am Git-Stand `f1b383b2344ab03ae8f79f41289360a6bd4394bd` aus [loda-programs](https://github.com/loda-lang/loda-programs/tree/f1b383b2344ab03ae8f79f41289360a6bd4394bd). Das unabhängige `loda-cpp` 26.8.1 führt jedes Programm aus. Der Prüfer vergleicht Indizes und Werte und misst Länge, gezählte Schritte und native Laufzeit. Bei einem vorhandenen Programm vergleicht er dieselben Eingaben. Eine Verbesserung erfordert mindestens einen besseren und keinen schlechteren Wert bei Länge und Schritten. Bei fehlendem Programm meldet er Umfang und Ergebnis der endlichen Referenzprüfung. Als Referenz dient ein b-File mit höchstens 1.000 oder bei `full_check` 100.000 Werten. Das verfügbare Git-Archiv enthält die kürzeren Listen der offiziellen Einträge. [LODA-Interpreter](https://github.com/loda-lang/loda-cpp/releases/tag/v26.8.1) · [OEIS-Snapshot](https://github.com/oeis/oeisdata/tree/bad7b4f6390ba97a8a74ae5622c6dd7da5606216)

Für die bereits besetzten Catalan-Zahlen A000108 liefern beide Programme alle 31 veröffentlichten Werte. Das aus 25 Werten gelernte Programm hat 22 Anweisungen und benötigt 9.052 Schritte. Der vorhandene LODA-Code erreicht dasselbe mit fünf Anweisungen und 155 Schritten.

Unter den 10.000 TM-Folgen waren 2.406 zulässig und ohne vorhandenes Programm. Acht von 25 anonymen Werten gelernte Programme überstanden die Prüfung auf ausführbare Initialisierung. Sechs scheiterten bereits an den folgenden veröffentlichten Gliedern. Zwei bestanden den nativen Prüfer auf allen verfügbaren Werten im Git-Eintrag. Bei A059557 waren das 71 Werte, bei A060981 waren es 49. Beide Programme scheiterten anschließend an der veröffentlichten mathematischen Definition. Für A059557 lieferte das Programm an Index 2.146 erstmals 2.861 statt 2.860, für A060981 an Index 62 erstmals 6.847 statt 7.523. Die zweite Prüfung benutzt die OEIS-Definition erst nach dem Einfrieren der Programme. [Gegenprüfung](check_definitions.py) · [A059557](https://oeis.org/A059557) · [A060981](https://oeis.org/A060981)

## Zwei freie Programme unter neueren OEIS-Einträgen

Ein zweiter Versuch ordnet alle zulässigen, im LODA-Snapshot freien A-Nummern ab A400000 nach dem SHA-256 von `Regelsuche-LODA-20261206/` und der A-Nummer. Die ersten 512 bilden die Stichprobe. Bei 328 stehen mindestens 35 Zahlen im OEIS-Eintrag. Der Sucher erhält jeweils die ersten 25 Werte und den Offset. Sechs Kandidaten lassen sich ausführen. Vier widersprechen den nächsten veröffentlichten Zahlen. Die beiden übrigen erfüllen außerdem die veröffentlichte Formel beziehungsweise Periode.

* **A400618.** Das Programm findet aus den Startwerten 1 und 21 die Rekurrenz `(22n+27) a(n+2) = (10n+9) a(n) + (12n+114) a(n+1)`. Einsetzen des publizierten kubischen Polynoms `(16n³+24n²+20n+3)/3` ergibt auf beiden Seiten dasselbe Polynom. Die Startwerte stimmen und der Leitkoeffizient ist für alle n ≥ 0 positiv. Damit folgt die Gleichheit für jeden Index durch Induktion. [Erzeugtes Programm](A400618.asm) · [OEIS](https://oeis.org/A400618)
* **A401353.** Das Programm lernt drei Restklassen mit den Anfangswerten 1, 5 und 3. Jeder lokale Schritt bildet x auf 7−x ab. Zwei Schritte ergeben den Ausgangswert. Daraus folgt für alle n ≥ 0 die im Katalog beschriebene Wiederholung von 1, 5, 3, 6, 2, 4. Der Export verwendet die Parität des lokalen Index für diese Involution. [Erzeugtes Programm](A401353.asm) · [OEIS](https://oeis.org/A401353)

Beide Programme bestehen `loda-cpp check` mit jeweils 1.000 unabhängig aus den veröffentlichten Regeln berechneten Werten, davon 975 außerhalb des Lernpräfixes. Die kurzen offiziellen Listen im Git-Eintrag enthalten 39 beziehungsweise 80 Zahlen. Ergebnisse für beide Katalogläufe und die längere Prüfung stehen in den [Messdaten](loda-results.json). Beide Programme wurden am 6. Dezember 2026 unter dem Namen Regelsuche beim LODA-Projekt eingereicht. [LODA-PR #417](https://github.com/loda-lang/loda-programs/pull/417) wurde am 11. Dezember 2026 um 19:48:28 UTC aufgenommen; Merge-Commit `267b4efcd8cbedcc8d69e63f6625f934b918036b`. Dieser Status wurde am 12. Dezember erneut geprüft. Die ursprünglichen Lern- und Prüfbelege bleiben unverändert.

## Nachgewiesene Polynomdarstellung beim SDK-Export

Für eine gelernte polynomiale Rekurrenz sucht `LodaRecurrences.export` eine gleichwertige ganzzahlige Polynomfolge bis Grad sechs. Der Export berechnet die Newton-Koeffizienten aus den Anfangswerten und erforderlichenfalls weiteren exakten Rekurrenzschritten. Er prüft alle Anfangswerte. Nach Einsetzen der Polynomfolge in die Rekurrenz hat das Restpolynom höchstens den Grad der Folge plus den Indexgrad des Operators. Für die so ermittelte Gradgrenze d beweisen d+1 verschiedene exakt geprüfte Nullstellen die Identität. Die Vorwärtsdifferenzen des Leitkoeffizienten liefern ein hinreichendes Vorzeichenkriterium für sämtliche ganzzahligen Indizes ab dem Startindex. Damit bleibt die Fortsetzung eindeutig. Wo dieser Nachweis ausbleibt oder das Rechenbudget ausgeschöpft ist, erzeugt das SDK das ursprüngliche Schleifenprogramm.

Für A400618 erzeugt das SDK aus 25 Beobachtungen zwei Darstellungen desselben Polynoms. Die Horner-Auswertung verwendet die letzte Multiplikation direkt im Ergebnisregister. So braucht sie acht Anweisungen. Eine Suche prüft zusätzlich Ausdrücke `u·binom(h·t+s,d) + v·t + w` mit dem lokalen Index `t = n−Anfangsindex`, dem Polynomgrad `2 ≤ d ≤ 6`, `1 ≤ h ≤ 4` und `0 ≤ s ≤ d`. Die d-te Vorwärtsdifferenz geteilt durch `h^d` muss das ganzzahlige `u` ergeben. Die Werte bei null und eins bestimmen `w` und `v`. Die Übereinstimmung an allen `d+1` ganzzahligen Stellen von null bis d beweist die Identität beider Polynome. Der Binomialvergleich ist auf betragsmäßig höchstens 256 Bit breite Stützwerte begrenzt. Nur eine strikt kürzere Darstellung ersetzt Horner bei der Standardauswahl.

Für A400618 lautet die gefundene Identität `a(n) = 4·(binom(2n+2,3) + n) + 1`. Hier ist `v = u = 4`, sodass die Addition vor der Multiplikation mit vier erfolgen kann. Die [Binomialfassung](A400618-binomial.asm) braucht sieben Anweisungen und 7.000 native Schritte für 1.000 Indizes. Die [Horner-Fassung](A400618-horner.asm) benötigt acht Anweisungen und 8.000 Schritte, das [ursprüngliche Programm](A400618.asm) 34 Anweisungen und 11.998.024 Schritte. Alle drei stimmen über die Indizes 0 bis 999 mit dem expliziten kubischen Polynom überein. Für A401353 verwendet das SDK das Restklassenmodell.

Auf demselben Rechner wurde jede der beiden kurzen Fassungen fünfmal mit `loda profile DATEI -t 10000 -l error` für die Indizes 0 bis 9.999 gemessen. Die Startreihenfolge wechselt pro Paar. Erfasst ist die vom Interpreter ausgegebene Profilzeit. Mit der Binomialoperation spart das Programm einen gezählten Schritt. Die Horner-Fassung war in vier von fünf Paaren schneller. Für andere Interpreter, Rechner oder Indizes kann sich die Reihenfolge ändern.

| Paar | Zuerst ausgeführt | Horner, ms | Binomial, ms |
| --- | --- | ---: | ---: |
| 1 | Horner | 9,117 | 9,500 |
| 2 | Binomial | 7,913 | 11,883 |
| 3 | Horner | 12,200 | 9,864 |
| 4 | Binomial | 8,520 | 10,360 |
| 5 | Horner | 8,488 | 10,985 |
| Median | | **8,520** | **10,360** |

`fit.lodaProgram()` wählt unter den geprüften Kandidaten die kleinste Anweisungszahl. `fit.lodaProgram(LodaRecurrences.PolynomialEncoding.HORNER)` fordert die Horner-Darstellung eines nachgewiesenen Polynoms an. Die native Testsuite vergleicht beide Möglichkeiten für direkte Polynomreferenzen der Grade null bis sechs über jeweils 1.000 Werte, auch für negative Startindizes, negative Werte und ganzzahlige Polynome mit gebrochenen Monomkoeffizienten.

## Reproduzieren

Java 25 und ein lokaler Checkout von Regelsuche genügen für TM-OEIS. Die LODA-Prüfungen benötigen zusätzlich den Interpreter sowie die oben angegebenen beiden Git-Snapshots mit den verwendeten Git-Objekten. Die abschließende Referenz ist nach dem Lernen austauschbar, etwa gegen längere Original-b-Files. Die lokalen Befehle erzeugen Berichte und Assembly-Dateien im angegebenen Ausgabeverzeichnis.

```sh
./mvnw -pl regelsuche-discovery-sdk -am test-compile
CP=$(find "$PWD" \( -path '*/target/classes' -o -path '*/target/test-classes' \) | paste -sd:)
python3 docs/research/tm-oeis/evaluate.py OEIS_easy.txt /tmp/tm-score --classpath "$CP"
python3 docs/research/tm-oeis/loda_panel.py --tm OEIS_easy.txt --classpath "$CP" \
  --oeis /data/oeisdata --programs /data/loda-programs --output /tmp/tm-loda
python3 docs/research/tm-oeis/check_definitions.py /tmp/tm-loda
python3 docs/research/tm-oeis/loda_panel.py --classpath "$CP" \
  --oeis /data/oeisdata --programs /data/loda-programs --output /tmp/current-loda
python3 docs/research/tm-oeis/check_definitions.py /tmp/current-loda --recent
python3 scripts/loda_verify.py A123456 /path/candidate.asm /path/b123456.txt \
  --programs /data/loda-programs --observed 25
```

Der direkte SDK- und Interpretervergleich läuft mit Java 25 und einem lokalen `loda-cpp`:

```sh
LODA_BIN=/path/to/loda ./mvnw -pl regelsuche-discovery-sdk -am test \
  -Dtest=CertifiedLodaCatalogueTest,LodaRecurrencesTest,SequenceLodaExportTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

`LODA_BIN=/path/to/loda` aktiviert die nativen JUnit-Prüfungen für negative Startindizes, rollierende Fenster, drei verschiedene Restklassen und fehlerhafte Divisionen.


## Vollständige Perioden beim SDK-Export

Aus 25 Werten von A401353 gewinnt das SDK drei Restklassen mit dem Schritt `x ↦ 7−x`. Jede Klasse kehrt nach zwei Schritten zum Startwert zurück. Alle sechs Werte der Periode sind dadurch im gelernten Modell bestimmt. Allgemein lässt der Export für diesen Nachweis konstante Restklassen und affine Involutionen zu. Eine kürzere Periode muss das ganze Wort ohne Rest kacheln.

Der Export versucht die Darstellung `min + g ((s i + b) mod m)` für den lokalen Index `i = n − Anfangsindex`. Dabei ist `g` der größte gemeinsame Teiler aller Abstände zum Minimum. Die Gleichheit an jedem Rest und die Kongruenz `s · Periode ≡ 0 (mod m)` sichern die Fortsetzung auch nach dem Periodenende. Für A401353 erfordert der Übergang 1→5 den Schritt 4 modulo 6. Er würde am vierten Wert 1 ergeben, dort steht 6.

Alternativ kodiert das SDK eine vollständige Periode als Stellen einer positiven Basis. A401353 hat die Basis 7 und das Wort `74271 = 1 + 5·7 + 3·7² + 6·7³ + 2·7⁴ + 4·7⁵`. Der Export begrenzt den Exponenten zuerst auf `i mod 6`, dividiert durch die entsprechende Potenz und liest den Rest modulo 7. Ein gemeinsamer Versatz erlaubt auch negative Werte. Unter den nachgewiesenen Darstellungen wird die mit den wenigsten Anweisungen gewählt, bei Gleichstand die kürzere Textdarstellung. Die Darstellung unterstützt höchstens acht Stellen und begrenzt das gepackte Wort sowie den größten benötigten Teiler auf 256 Bit. Bei einer nichtperiodischen Restklasse oder einer Tabelle außerhalb dieser Grenzen bleibt der bisherige Restklassenexport verfügbar.

| A401353 für Index 0 bis 999 | Anweisungen | Schritte im Originalinterpreter | Übereinstimmende Referenzwerte |
| --- | ---: | ---: | ---: |
| Eingereichtes Restklassenprogramm | 31 | 37.000 | 1.000 |
| SDK-Export mit nachgewiesener Periode | 6 | 6.000 | 1.000 |

Beide Programme werden gegen dieselbe veröffentlichte Periode ausgewertet. 975 Referenzwerte liegen hinter den 25 Lernwerten. Weitere native SDK-Tests vergleichen konstante Folgen, affine modulare Folgen und nichtaffine Perioden mit vier, sechs und acht Stellen an positiven und negativen Startindizes. Dazu gehören negative Folgenglieder und ein 128 Bit breites gepacktes Wort. Die Modulprüfungen decken außerdem eine fehlerhafte Bestätigung, eine am Periodenübergang scheiternde Projektion, eine unbeschränkte Polynomfolge und den Rückfall bei zu breiten Tabellen ab.

**Transfer auf TM-OEIS.** Auf der oben fixierten Datei mit 10.000 Folgen haben 161 Präfixe von 25 Werten eine Periode von höchstens acht, bei mindestens 35 vorhandenen Werten. Die Auswahl verwendet nur das Präfix. Für die Messung erhält `SequenceGenerators.discover(0, prefix, Limits.standard())` diese 25 Werte. Von der Familie `INTERLEAVED` wird jeweils der erste akzeptierte Export genommen. Das ergab 141 Programme. Für die übrigen 20 Präfixe mit Periode fünf oder sieben lieferte diese Familie kein Modell. Für jede Zeile prüfen `loda eval -b` und `loda eval -b -s` beide Programmversionen über alle in der Datei vorhandenen Werte, beginnend beim relativen Index null.

Auf den 11.540 verglichenen Indizes erzeugten die alten und neuen Programme identische Werte. Jeder der 141 Exporte wurde kürzer und benötigte weniger Schritte. Die Gesamtsumme sank von 278.792 auf 38.349 native Schritte. Bei 132 Folgen stimmten alle Katalogwerte, bei neun brach die aus dem Präfix abgeleitete Periode später. Der Export belegt die Gleichheit mit dem gelernten Modell. Die neun Gegenbeispiele begrenzen seine Aussage über die zugrundeliegende Folge. [Einzelwerte, Programmgrößen und Schritte](periodic-export-transfer.tsv)

Der [Definitionsvergleich](definition-replay/README.md) prüft unterstützte OEIS-Formeln und Perioden direkt am eingefrorenen Programm.

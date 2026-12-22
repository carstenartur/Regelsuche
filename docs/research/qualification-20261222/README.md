# Erneute Qualifikation am 22. Dezember 2026

Öffentlicher Vergleich des eingereichten joint-Profils (b5b450ace959abe4892fc4694d846d8ddae694df) mit AdaptivePortfolio.sparse auf Basis von ade60778be2c9953aae5fead3018842c508dd711. Keine private Wertung.

Die Entwicklung verwendet 768 Aufgaben. Nach Export ergeben sich 162 gegenüber 378 strengen Treffern, 43 gegenüber 18 Extremfällen und 21 gegenüber 8 Aufgaben mit nichtendlichen Vorhersagen. Java liefert im alten Profil 161 Treffer. Zwölf alte Aufrufe überschritten unter Last 30 Sekunden, lieferten bei Wiederholung innerhalb der Frist dieselben Trefferentscheidungen. Die alte API besitzt keine kooperative Frist. Die neue Suche nutzt 30 Sekunden und jeweils 20 Millionen Einheiten für Erzeugung und Anpassung. Kein Vergleich gleicher CPU-Zeit.

Die 17 früher verbleibenden Extremfälle umfassen drei konstante Trainingsantworten, zwei quantisierte Potenzfälle, vier gekoppelte Exponentialnenner, zwei starke Ausschläge und sechs weitere Definitionsbereichsprobleme. Der experimentelle Medianersatz in qualified.py verschlechtert elf von zwölf betroffenen Fehlern. Die extremen Fälle bleiben gleich häufig. Keine Aktivierung als Standard. Exakt darstellbare kleine Brüche werden nur bei gleicher numerischer Auswertung auf Trainings- und Kontrollpunkten übernommen.

Für die frische Stichprobe wurden die bekannten 256 + 256 + 64 Familien ausgeschlossen. Pro neuer Familie eine permutierte Ziehung. Vorab festgelegte Kriterien siehe frozen. Der offizielle lokale Auswerter meldet 6 gegenüber 28 symbolischen Treffern, 22 Gewinne und keinen Verlust. Einseitiger exakter gepaarter Binomialtest p = 2,38e-7. Numerisch 18 gegenüber 56, extrem 9 gegenüber 7, nichtendlich 2 gegenüber 1. Kein Medianersatz ausgelöst. Die Familien stammen aus dem öffentlichen Korpus. Zeitlimits des Originalauswerters können Anerkennungen beeinflussen.

## Reproduktion

Im Arbeitsverzeichnis des [Summenversuchs](../feature-discovery-20261222/README.md) nach dessen Vorbereitung die Skripte aus diesem Verzeichnis ablegen. Mit demselben Python-Pfad und dem dort gepinnten autorenseitigen Quellstand python generate.py author ausführen. Die Liste fresh.list in zwei Verzeichnissen gleich auf Dateien p00 bis p03 aufteilen. Jede Datei im alten Klassenpfad an Replay sowie im neuen an SparseRun robust standard übergeben. Ausgaben je Eingabe pNN als pNN.tsv ablegen. Dann python score22.py fresh.json freshOld freshNew 5 und die Ausgabe an python summ.py als Datei übergeben.

hold.tsv enthält Kennung und Exportentscheidung, danach je fünf Felder für joint, sparse und den überprüften Export. Je Block folgen numerischer Treffer, symbolische Bestätigung, Extremindikator, nichtendliche Vorhersage und skalierter RMSE.

Der CAVA-Versuch verwendet den unveränderten Auswerter aus cavalab/srbench 1a15b21e78b2b2ae45e5c45679f53d00452e4b16 im Ordner experiment. Fit.java mit Learn, Train sowie Matrix aus dem dynamischen Versuch kompilieren, für den Matrixleser die Breite auf 16 setzen. CP auf diese Klassen und die Maven-Module setzen. Aufruf python cava.py 0 datasets/*.tsv.gz mit den PMLB-Dateien. Ein Seed, 75/25-Aufteilung, maximal 256 Trainingspunkte, vollständige Testmenge. Keine offizielle Rangliste.

Entwicklung und Auswertung mit OpenAI Codex.

## Weitere Prüfungen

Nach Maven test-compile in einem leeren Arbeitsordner bash /pfad/zum/checkout/docs/research/qualification-20261222/run-profile.sh /pfad/zum/checkout ausführen. Für spätere Aufrufe die Variablen CP und PYTHONPATH wie im Skript setzen. submit22.py liest ein neues privates Aufgabenpaket und schreibt nur lokal eine JSON-Datei. Der Selbsttest prüft die numerische Reihenfolge bei vertauschter Eingabereihenfolge und ungültige Indizes. Private Aufgaben und Einreichungskennungen gehören nicht ins Repository.

Der unveränderte SRBench-Auswerter erreicht mit dem Forschungsadapter bei 101 von 119 Feynman- und allen 14 Strogatz-Fällen ein Test-R² über 0,99. Drei Feynman-Ergebnisse sind negativ, darunter I_9_18 mit allen neun Eingaben. Das ist eine einzelne lokale Wiederholung. Der Layoutnachweis bezieht sich auf den bestehenden Upstream-Adapter und nicht auf den Forschungsadapter.

## Robuste dynamische Modelle

Impulse.java erzeugt 20 unabhängige Dreiergruppen. Die Trainingsausgabe enthält ab Index 27 alle 40 Messungen einen Fehler von ±8. Validierung und Prüfung bleiben sauber. Die robuste Variante verbessert alle 20 gestörten Versuche. Der Median des RMSE sinkt von 0,124927 auf 0,002455. Bei sauberen Reihen liegen beide Mediane unter 2e-15. Die robuste Variante benötigt vier QR-Anpassungen je Struktur statt einer.

Für die realen Messungen verwendet Dynamics.java dieselbe Aufteilung wie zuvor. Die Datei dynamic.tsv enthält in durch Leerzeichen getrennten Feldern Testmarkierung, Strecke, Verfahren, Abschnitt und RMSE in Volt. Die robuste Korrektur erzielt bei Silverbox 0,223972, 0,287901 und 0,236115 mV. Die ungewichtete Korrektur gewinnt in beiden Pfeilabschnitten. Bei Wiener-Hammerstein gewinnt der längere lineare Filter. Auf der Parallelstrecke gewinnt die robuste Variante nur in Abschnitt 0. Die Tests dienen der Berichterstattung und wählen keine Struktur aus.

## Vollständige lokale Auswertung

Die Tabelle dev.tsv hat das Format von hold.tsv. Der alte Export erhält 51 symbolische Anerkennungen. Das neue Profil erreicht 183 vor und 191 nach der Exportprüfung. Zehn Gewinne und zwei Verluste entfallen auf die Nachbearbeitung, die Auswertung ist zeitabhängig. Numerische Treffer und symbolische Bestätigungen sind unterschiedliche Kriterien. 187 numerische Treffer bleiben symbolisch unbestätigt. Bei 24 davon sind sämtliche Trainingsbeträge kleiner als 1e-8, bei vier weiteren liegen weniger als vier verschiedene Trainingsantworten vor. Die übrigen 159 erfordern eine weitere Untersuchung. In case-analysis.tsv sind die 17 früheren Extremfälle, die weitere extreme Aufgabe und alle geänderten symbolischen Entscheidungen der Exportstufe dokumentiert. Alle 17 bleiben extrem. Der weitere Fall syneq_3649 ist zugleich der einzige verlorene numerische Treffer gegenüber dem alten Export.

Bei den 128 neuen Familien bleiben die symbolischen Ergebnisse vor und nach der Nachbearbeitung identisch. 39 numerische Gewinne stehen einem Verlust gegenüber. Median der Suchzeiten je Aufgabe 0,172 gegenüber 0,809 Sekunden. Die Maxima betragen 2,76 und 5,17 Sekunden. Die alte Messung umfasst die Suche, die neue zusätzlich die Endauswahl. Je JVM steht ein aktiver Prozessor zur Verfügung. Die Laufzeit ist höher, trotz gleicher zulässiger Frist. Die 128 Familien sind vom Entwicklungspanel getrennt und nicht Teil des privaten Tests.

## CAVA mit und ohne Messrauschen

In der 1-Prozent-Serie bricht die ursprüngliche Auswertung von I_8_14 mit einem nichtendlichen Wurzelausdruck ab. Der Fehlversuch zählt bei den 119 Aufgaben mit. 87 davon und 13 von 14 Strogatz-Fällen erreichen R² > 0,99. Die experimentelle Option --distance untersucht Summen quadrierter Differenzen mit Potenzen ±1 und ±1/2 sowie einem gemeinsamen Produkt aus bis zu drei weiteren Variablen. Sie bestimmt die Skala auf drei Vierteln der Trainingspunkte und prüft das übrige Viertel. Die zusätzliche Suche wird separat berechnet und gehört nicht zum eingefrorenen ERBench-Profil.

Mit --distance erreichen 102/119 und 14/14 den Grenzwert ohne Rauschen. Mit Zielrauschen sind es 89/119 und 13/14. Alle 266 Auswertungen liefern endliche Metriken. Nur I_9_18 ohne Rauschen sowie I_8_14 und I_9_18 mit Rauschen ändern sich. I_9_18 verwendet alle neun Eingaben. Die Daten haben den Versuch motiviert. Fünf weitere Seeds je Problem bei 1 % Rauschen ergeben durchgehend R² > 0,99998 (repeat.tsv). Das prüft andere Aufteilungen derselben Aufgaben. Auf 48 synthetischen Distanzfällen mit permutierten Spalten bleibt der relative Fehler unter 2 %. Keine der 16 sinusförmigen Kontrollaufgaben löst einen Wechsel aus. Die synthetische Kontrolle vergleicht nur mit einer Konstanten.

Zum Wiederholen die Python-Dateien im Versuchsordner ablegen und python cava.py --distance 0.01 datasets/*.tsv.gz starten. Für weitere Aufteilungen --seed 20261223 bis 20261227 verwenden und getrennte Ausgabeordner nutzen. check_distance.py und controls.py prüfen die Paarbildung und die synthetischen Kontrollen. Die Eingabespalten sind nur bis Breite neun Teil dieser Zusatzsuche. Für größere Eingaben verbleibt das Modell der Java-Suche.

87 ausgewählte Maven-Tests liefen mit Java 25 ohne Fehler oder Auslassungen. Der unveränderte Layoutprüfer des Veranstalters bestätigt das Layout der bereits vorhandenen Methode. Eine Aufnahme des Forschungsprofils wurde nicht beantragt.

## Geprüfter Export aus der Java-Rangliste

Die lokale Abgabe verwendet standardmäßig `--export stable`. Das bisherige Einzelmodell und der historische Medianversuch bleiben mit `--export legacy` verfügbar. Der normale Java-Aufruf ohne Argument behält sein zweispaltiges Ausgabeformat. Nur `Fit --candidates` übergibt zusätzlich die Prüfsumme der Trainingsmatrix, den ausgewählten Vorschlag, den ursprünglichen Vorschlag und höchstens acht weitere Modelle samt Java-Vorhersagen. Doppelte Ausdrücke entfallen. Kein weiterer Suchlauf ist nötig.

Nach dem Aufbau mit `run-profile.sh` im selben Arbeitsverzeichnis den Klassenpfad und den Python-Pfad erneut setzen. Die folgenden Befehle setzen den absoluten Checkout-Pfad in der Umgebungsvariable REPO voraus.

```bash
export CP="$PWD/classes"
for m in core measurement-core validation egraph search math-algorithms; do
    CP="$CP:$REPO/regelsuche-$m/target/classes"
done
export PYTHONPATH="$REPO/scripts/erbench"
python -m unittest -v test_export_selection
python check_submission.py
python submit22.py tasks.json answer.json --export stable --audit decisions.json
python submit22.py tasks.json guarded.json --export guarded --audit sign-decisions.json
```

Die Dateien bleiben lokal. Das Antwortformat enthält nur die Kennung und die geordneten Formeln. Das separate Prüfprotokoll enthält je Aufgabe die Matrixprüfsumme, den Rang in der deduplizierten Auswahl, Änderungen und gegebenenfalls Vorzeichenannahmen. Ein abgebrochener Java-Aufruf, eine fremde Prüfsumme oder ein unvollständiger Vorhersagevektor beendet die Verarbeitung vor dem Schreiben der Abgabe.

- `original` wählt den ersten Kandidaten, dessen direkte und symbolisch normalisierte Auswertung an allen Trainingspunkten zur Java-Vorhersage passt. Die Toleranz beträgt `1e-8 + 1e-6 * abs(native)`. Nur wenn die vollständige Liste keinen gültigen Ausdruck enthält, wird der Trainingsmedian mit Rang −1 vermerkt.
- `stable` prüft verschobene und neu kombinierte Eingaben. Bei nichtendlichen Vorhersagen oder sehr großen Ausschlägen eines ungenauen Modells kann ein vorhandener anderer Kandidat gewählt werden. Eine reelle Fortsetzung einer gebrochenen Potenz wird als Modelländerung protokolliert. Kürzere Zahlen und Ausdrücke müssen auf Trainings- und Prüfpunkten bestehen. Nach der Änderung müssen beide Auswertungen zum selben Java-Modell passen. Geht ein vollständiger Trainingstreffer verloren, bleibt die Ausgangsformel erhalten.
- `guarded` darf zusätzlich bei einer relativen Abweichung bis 10⁻¹² für direkte Eingaben in Logarithmus und Quadratwurzel ein Vorzeichen annehmen. Mindestens fünf unterschiedliche Beobachtungen müssen dasselbe strikte Vorzeichen besitzen. Der kleinste Betrag muss das 1,25-Fache der Spannweite übersteigen. Das ist eine Hypothese, die außerhalb des beobachteten Bereichs falsch sein kann. Daher ist das Prüfprotokoll für diesen CLI-Modus erforderlich.

### Ausgangsversuch mit eingefrorenen Vorschlägen

Im öffentlichen Vorversuch stieg die symbolische Recovery bei denselben Ranglisten über 1.065 Familien von 78 auf 88 ohne und 117 mit Vorzeichenannahmen. Die numerischen Treffer stiegen von 308 auf 310, die Extremfehler sanken von 41 auf 36. 768 Fälle dienten der Entwicklung. Auf den letzten 297 Familien waren es 18, 21 und 26 symbolische Treffer. Die 83 numerischen Treffer und 11 Extremfehler blieben gleich. Neue Messungen sind erforderlich, um die Übertragbarkeit auf andere Ziehungen zu bestimmen.

Die Implementierung in [export_selection.py](../../../scripts/erbench/export_selection.py) prüft nun jede Änderung gegen genau den zugehörigen nativen Vektor und lässt einen erforderlichen Median unverändert. Die [Regressionstests](../../../scripts/erbench/test_export_selection.py) verwenden nur synthetische Eingaben. Die symbolischen Vergleichswerte sind lokale Ergebnisse des [öffentlichen Auswerters](https://huggingface.co/datasets/EquationDiscovery/Equation_Recovery_Benchmark/blob/95bf15c27de68c3f170ca6140d2e4a811c60344f/src/metrics.py). Sie lassen keine direkte Hochrechnung auf eine offizielle Abgabe zu.

Implementierung und Versuche mit OpenAI Codex.

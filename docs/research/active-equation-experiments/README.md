# Neue Messungen kaufen, Hypothesen neu anpassen und erneut entscheiden

Zwei anfangs gleich laufende Sensoren lassen offen, welcher die Zielgröße bestimmt. Im SDK kann eine Messung mit getrennt eingestellten Sensoren diese Frage klären. Für längere Versuchsreihen müssen nach der Messung sowohl die Parameter als auch die möglichen Formeln überprüft werden. Die folgende Schleife verwendet nur die bereits gekauften Messwerte.

## SDK für skalare Zielgrößen

`ActiveEquationExperiments.run` nimmt Kalibrierungsdaten, eine Liste erreichbarer Einstellungen, ein ganzzahliges Gesamtbudget, Suchoptionen und eine Messfunktion entgegen. Jede Einstellung hat positive Kosten und eine absolute Auflösung in Einheiten der Zielgröße. Ein Menüeintrag ist einmal verfügbar. Unterschiedliche Einträge mit identischen Koordinaten erlauben Wiederholungen. Für jede bezahlte Messung wird genau einmal die Messfunktion aufgerufen. Ein leeres Menü oder ein aufgebrauchtes Budget liefert das letzte Suchergebnis.

```java
var options = new ActiveEquationExperiments.Options(EquationSearchOptions.standard(),
        0.05, 16, 2.0, ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST, 31);
var result = ActiveEquationExperiments.run(calibrationX, calibrationY, offers, 12,
        options, offer -> instrument.measure(offer.inputs()));
var ranked = result.equations().ranked();
for (var round : result.rounds()) {
    round.forecast().ifPresent(plan ->
            System.out.println(plan.compatibleWith(round.observed()).size()));
}
```

Pro Einstellung untersucht die vorhandene SDK-Messplanung die anhand interner Validierung zugelassenen Kandidaten. Der Gewinn ist die Zahl der Kandidaten, die eine einzige Messung im ungünstigsten Fall unterscheiden kann, geteilt durch die Kosten. Die effektive Auflösung ist das Maximum aus vorgegebener absoluter Auflösung und einem Vielfachen der gepoolten, innerhalb wiederholter identischer Einstellungen geschätzten Standardabweichung. Ohne Wiederholungen bestimmt die vorgegebene Auflösung den Vergleich. Die empirische Schätzung liefert keine garantierte Fehlergrenze.

Jede Runde speichert die vor der Messung festgeschriebenen Vorhersagen. Der Messwert kann alle, einige oder keine stützen. Anschließend läuft die konfigurierte numerische Suche auf sämtlichen erworbenen und ursprünglichen Beobachtungen neu. So können alle angepassten Koeffizienten und die angebotenen Formelstrukturen wechseln. Kann keine bezahlbare Einstellung unterscheiden, wird gleichverteilt weiter erkundet. `Policy.UNIFORM` wählt in jeder Runde unter allen noch bezahlbaren Einstellungen gleichverteilt und verwendet denselben Fitter.

Vier feste Ziehungen mit zwei möglichen Sensoren als Ursache ergeben acht Kalibrierungen. Drei Kosteneinheiten stehen zur Verfügung. Die gezielte Strategie kauft in **8/8** Fällen zuerst den für eine Einheit angebotenen trennenden Versuch, die Zufallswahl in **0/8**. Auf je zwei weiteren, erst nach der letzten Anpassung abgefragten Einstellungen beträgt der mittlere absolute Fehler bei gezielter Auswahl **unter 0,000001**, bei einheitlicher Zufallsauswahl **1,543207**. Die Kalibrierungen sind kontrollierte lineare Gesetze. Die beiden Sensorwerte sind anfänglich exakt kollinear. Das Ergebnis darf daher nicht auf beliebige Gesetze übertragen werden.

## Unabhängige Trajektorien im öffentlichen DiscoverPhysics-Simulator

Der Python-Versuch verwendet den öffentlichen N-Body-Simulator von [DiscoverPhysics, Revision 33b7fa9](https://github.com/SampsonML/DiscoverPhysics/tree/33b7fa9df96de9c35744efd181ca7e5a8dd60ad5). Der Lerner erhält eine Messfunktion und das Eingabeformat der Topologie. Weltenname, Quellgleichungen, versteckte Teilchen und Bewertungsrubrik sind keine Eingaben der Modellsuche. Der Adapter ermittelt die Beschleunigungen aus beobachteten Geschwindigkeitsdifferenzen. Radiale Basisfunktionen werden über die Zeitintervalle mit der Trapezregel gemittelt. Jedes Modell wird auf ganzen zurückgehaltenen **Trainingstrajektorien** gegenüber allen anderen bewertet. Nach der Auswahl passt der Fitter seine Koeffizienten an alle bisherigen Trajektorien an.

- Bei einem festen Quellteilchen konkurrieren Abstandspotenzen, exponentielle Abschirmungen und Potenzen der beiden beobachteten Teilcheneigenschaften. Als Alternativen prüft der Lerner eine konstante Zusatzbeschleunigung und ein aus den gemessenen Beschleunigungsrichtungen geschätztes verschobenes Zentrum.
- Bei einem sichtbaren Hintergrund und fünf neutralen Sonden vergleicht er Wechselwirkungen zwischen den sichtbaren Teilchen, ein glattes effektives Feld um deren Schwerpunkt sowie deren Kombination. Alle sichtbaren Teilchen werden integriert. Ein effektives Feld lässt weder Anzahl noch Bahnen einzelner unsichtbarer Quellen erkennen.
- Bei gezielter Auswahl entscheidet die Streuung der Beschleunigungsvorhersagen über den nächsten Versuch. Jede Trajektorie hat dieselben Kosten. Gelerntes Modell, ausführbare Funktion `discovered_law`, ihre aus den geschätzten Parametern erzeugte Erklärung sowie die tatsächlich gekauften Versuche lassen sich getrennt ausgeben. Diese an die jeweilige Teilchentopologie angepasste Suche ist ein Python-Benchmarkadapter. Die allgemeine skalare Messplanung ist ein Java-SDK-Einstieg.

Für jeden Seed und jede Strategie stehen **fünf Experimente** zur Verfügung. Dazu gehören zwei gemeinsame Kalibrierungen und drei weitere, aus demselben Menü von 16 Einstellungen gewählte Versuche. Die Simulator- und Zufallsseeds sind 2141 und 9029. Die Positionsmessungen erhalten Gauß-Rauschen mit Standardabweichung 0,002, der Simulator fügt den Geschwindigkeiten das nach Messintervall skalierte Rauschen hinzu. Erst nach dem Festschreiben des Modells werden vier neue Einstellungen pro Seed aus einem getrennten Zufallsstrom gezogen und die sauberen Trajektorien bewertet.

Die lokale Kennzahl dividiert den mittleren quadratischen euklidischen Positionsfehler durch die mittlere zeitliche Positionsvarianz der zu bewertenden Teilchen auf **derselben** Testtrajektorie. Ein Fehlschlag des Integrators wird nicht als endlicher Fehler geführt. Die öffentliche Rangliste verwendet ein eigenes Bewertungsprotokoll und eine zusätzlich beurteilte Erklärung. Hier wurden weder eine LLM-Bewertung noch eine private Welt verwendet. [Wettbewerbsprotokoll](https://sampsonml.github.io/DiscoverPhysicsLeaderboard/)

| Welt | Median lokaler normierter Fehler, gezielt | Median, zufällig | Gezielt kleiner, von 8 gepaarten Testtrajektorien | Unter 0,1, gezielt / zufällig |
|---|---:|---:|---:|---:|
| gravity | 0,00000295 | 0,00000508 | 8 | 8 / 8 |
| fractional | 0,00005264 | 0,00001098 | 2 | 8 / 8 |
| yukawa | 0,00002519 | 0,00001991 | 5 | 8 / 8 |
| dark_matter | 0,237865 | 0,245231 | 6 | 0 / 0 |

Alle fünf Käufe je Verfahren und Seed wurden ausgeführt. Gezielt ist der Fehler in **21/32** Paaren kleiner. Die beiden Strategien erreichen beide **24/32** Trajektorien unter 0,1. Die vier Testtrajektorien eines Seeds teilen dasselbe angepasste Modell. Die Stichprobe genügt nicht für einen allgemeinen Vorteil. Besonders bei den verborgenen beweglichen Quellen reichen das sichtbare Paarmodell und das glatte Zusatzfeld für genaue Langzeitvorhersagen nicht aus. [Einzelwerte](trajectories.tsv) · [Geschätzte Modelle und Validierungsfehler](fits.tsv)

### Wie viele Experimente sind für dasselbe Fehlerziel nötig?

Wir haben beide Verfahren mit zwei, drei, vier und fünf gekauften Experimenten je Welt und Seed erneut ausgeführt. Jedes Budget beginnt mit denselben zwei Kalibrierungen. Die Messdaten eines kürzeren Laufs stimmen mit dem entsprechenden Anfang des längeren Laufs derselben Strategie überein. Die vier unabhängigen Testtrajektorien je Welt und Seed, die Rauschstärke und das Fehlerziel (lokaler normierter Positionsfehler **kleiner als 0,1**) bleiben über alle vier Budgets gleich. Die Testwerte beeinflussen weder die Auswahl der Messungen noch die Anpassung der Modelle.

| Experimente je Lauf | Gezielt unter 0,1 | Zufällig unter 0,1 | Gezielt kleinerer Fehler, von 32 Paaren |
|---:|---:|---:|---:|
| 2 | 24/32 | 24/32 | 0 (32 Gleichstände) |
| 3 | 24/32 | 24/32 | 17 |
| 4 | 24/32 | 24/32 | 14 |
| 5 | 24/32 | 24/32 | 21 |

Bei beiden Strategien erreichen dieselben 24 Testtrajektorien das Ziel bereits mit den zwei Kalibrierungen. In sechs der acht Welt-Seed-Kombinationen bestehen damit alle vier Testtrajektorien. Beim erneuten Lauf mit Budget fünf stimmen alle 64 Fehlerwerte pro Kennzahl exakt mit dem ursprünglichen Bericht überein. Die acht Trajektorien von `dark_matter` verfehlen es auf jeder Stufe. Für keine der 32 gepaarten Trajektorien erreicht die aktive Strategie das Ziel früher. Zwei ist das kleinste geprüfte Budget. Ohne weitere Messung nach der Kalibrierung erzielen beide Verfahren die gleiche Zahl von Treffern wie nach drei Zusatzexperimenten. Der kleinere Zahlenfehler in 21 Paaren bei Budget fünf reicht damit in diesem Versuch für keine zusätzliche bestandene Trajektorie. Das erste bestandene Budget lässt sich hier nachträglich auf den Testdaten bestimmen. Für eine Einsatzentscheidung zum frühzeitigen Beenden wäre ein Kriterium aus den bis dahin verfügbaren Trainingsmessungen nötig. [Alle 128 gepaarten Einzelwerte über die vier Budgets](budget-curve.tsv)

## Abbruch nach einer bezahlten Bestätigung

`ActiveEquationExperiments.runUntilConfirmed` ist ein optionaler Java-SDK-Aufruf für skalare Messgrößen. Eine vorhergesagte Zahl muss bei einer neu bezahlten Messung innerhalb der gewählten absoluten Toleranz liegen. Der reguläre Aufruf `run` arbeitet weiter mit dem vollständigen Budget.

Der DiscoverPhysics-Adapter prüft dagegen eine ganze Trajektorie des eingefrorenen Modells mit der normierten Fehlerschwelle 0,01. Für zwei Starts, vier Welten und zwei Auswahlverfahren ergeben sich die folgenden Vergleiche mit jeweils 40 Käufen und 32 unabhängigen Testtrajektorien pro Tabellenzeile. Die externe Erfolgsschwelle beträgt 0,1. [Vorab festgelegtes Protokoll](confirmation-protocol.md) · [Alle gepaarten Fehler](confirmation.tsv)

| Starts | Auswahl | Käufe bei Abbruch | Extern bestanden bei Abbruch / bei fünf Käufen | Verloren / gewonnen |
|---|---|---:|---:|---:|
| 2141, 9029 | gezielt | 31 | 24 / 24 | 0 / 0 |
| 2141, 9029 | zufällig | 30 | 24 / 24 | 0 / 0 |
| 47623, 73147 | gezielt | 32 | 24 / 25 | 1 / 0 |
| 47623, 73147 | zufällig | 29 | 24 / 25 | 1 / 0 |

Beide verlorenen Treffer stammen von Start 73147 und betreffen jeweils die zweite Testtrajektorie. In *yukawa* stieg der Fehler bei gezielter Wahl von 0,000974 auf 0,380658. In *fractional* stieg er bei zufälliger Wahl von 0,000635 auf 0,237574. Das Modell hat seine gekaufte Bestätigung jeweils bestanden, sein unabhängiger Fehler ist aber gestiegen.

## Abbruch nach zwei bezahlten Bestätigungen

Die Teilchensuche kann ein Modell nach vier Käufen zurückgeben, wenn die dritte und vierte gekaufte Trajektorie jeweils dessen Fehlergrenze 0,01 einhalten. Beide prüfen dieselben, vor dem dritten Kauf festgelegten Modellparameter. Die Auswahl der vierten Einstellung verwendet auch die Daten aus Kauf drei. Bei fünf Käufen erzeugt die Suche ihre endgültige Gleichung aus allen fünf Messungen. Die Qualifikation verwendet den öffentlichen Simulator und die Startpaare aus dem [vor Ausführung eingefrorenen Folgeprotokoll](confirmation-protocol.md#vorab-festgelegte-zweitprüfung-mit-zwei-bestätigungstrajektorien). [Alle 192 Einzelergebnisse](two-confirmations.tsv)

| Starts | Auswahl | Käufe mit zwei Bestätigungen / fest | Extern bestanden mit zwei Bestätigungen / fest, von 32 | Verloren / gewonnen |
|---|---|---:|---:|---:|
| 2141, 9029 | gezielt | 36 / 40 | 24 / 24 | 0 / 0 |
| 2141, 9029 | zufällig | 36 / 40 | 24 / 24 | 0 / 0 |
| 47623, 73147 | gezielt | 38 / 40 | 25 / 25 | 0 / 0 |
| 47623, 73147 | zufällig | 35 / 40 | 24 / 25 | 1 / 0 |
| 38851, 62497 (neu) | gezielt | 38 / 40 | 24 / 24 | 0 / 0 |
| 38851, 62497 (neu) | zufällig | 36 / 40 | 23 / 24 | 1 / 0 |

Insgesamt endeten 21 von 48 Modellanpassungen nach vier Käufen. Die anderen 27 gaben denselben Programmtext wie die unabhängige Referenzanpassung aus allen fünf Käufen zurück. Gegenüber der Einzelbestätigung besteht jetzt die zweite *yukawa*-Testtrajektorie bei gezielter Auswahl und Start 73147. Bei zufälliger Auswahl geht der zweite *fractional*-Test von Start 73147 weiterhin verloren (Fehler 0,237574 gegenüber 0,000635). Auf den neuen Starts kommt der erste *gravity*-Test von Start 38851 als Verlust hinzu (0,198981 gegenüber 0,000167). Bei gezielter Auswahl gab es über die sechs Starts acht eingesparte Käufe und unverändert 73/96 Treffer. Bei Zufallswahl gingen mit 13 eingesparten Käufen zwei der 73 Referenztreffer verloren. Jede Gruppe von vier Testtrajektorien teilt sich ein angepasstes Modell. Die kleine Zahl unabhängiger Starts begrenzt die Aussage zur Übertragbarkeit.

## Reproduktion

```bash
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ActiveEquationExperimentsTest \
    -Dsurefire.failIfNoSpecifiedTests=false
python -m unittest discover -s scripts/discover_physics -v
git clone https://github.com/SampsonML/DiscoverPhysics /tmp/DiscoverPhysics
git -C /tmp/DiscoverPhysics checkout 33b7fa9df96de9c35744efd181ca7e5a8dd60ad5
python -m venv /tmp/discoverphysics-env
/tmp/discoverphysics-env/bin/pip install numpy==2.3.5 scipy==1.17.0 'jax[cpu]==0.12.1' requests==2.34.2 pyyaml==6.0.3
export PYTHONPATH=/tmp/DiscoverPhysics/ScienceAgent:/tmp/DiscoverPhysics/PhysicsSchool
for budget in 2 3 4 5; do
    for world in gravity fractional yukawa dark_matter; do
        /tmp/discoverphysics-env/bin/python scripts/discover_physics/run.py --world "$world" \
            --seeds 2141 9029 --budget "$budget" --noise 0.002 --output "target/discover-physics/$budget"
    done
done
/tmp/discoverphysics-env/bin/python scripts/discover_physics/budget_curve.py target/discover-physics \
    docs/research/active-equation-experiments/trajectories.tsv target/discover-physics/budget-curve.tsv
```

Die lokalen Python-Regressionen setzen NumPy und SciPy voraus. Sie prüfen unter anderem die Wiederentdeckung eines verschobenen harmonischen Zentrums mit unbekannter Teilchenkopplung, die exportierte Trajektorienfunktion und die Translationssymmetrie der Mehrteilchenausgabe.

Zur Reproduktion der Einzelbestätigung wird `run.py` je Welt einmal ohne und einmal mit `--stop-nmse .01` auf denselben Starts aufgerufen. Die beiden Ausgabeverzeichnisse enthalten je Start und Auswahlverfahren den eingefrorenen Quelltext, die bezahlten Messungen und die separat bewerteten Testtrajektorien. `confirmation_study.py ORIGINAL_FIXED FRESH_FIXED ADAPTIVE OUTPUT.tsv` vergleicht die angeforderten Einstellungen und gemessenen Antworten paarweise.


Für die Zweitprüfung dienen sechs Starts und dieselben Einstellungen. Die NumPy-, SciPy-, JAX- und Simulatorumgebung wird wie oben eingerichtet. Die festen Vergleichsverzeichnisse enthalten beide Auswahlverfahren und alle vier Welten für die jeweils angegebenen Starts.

```sh
for world in gravity fractional yukawa dark_matter; do
    python scripts/discover_physics/run.py --world "$world" \
        --seeds 2141 9029 47623 73147 38851 62497 --budget 5 --noise .002 \
        --stop-nmse .01 --confirmations 2 --output target/physics-two
    python scripts/discover_physics/run.py --world "$world" --seeds 38851 62497 \
        --budget 5 --noise .002 --output target/physics-fixed-replication
done
python scripts/discover_physics/confirmation_study.py ORIGINAL_FIXED FRESH_FIXED \
    target/physics-two target/physics-two.tsv \
    --two-confirmation-replication target/physics-fixed-replication
```

## Form des zusätzlichen Hintergrundfelds

Eine separate Anpassung auf denselben gekauften Bändern prüft, ob die sichtbare Wolkenform das radiale Schwerpunktfeld verbessern kann. Bei sechs historischen und zwei neuen Starts stieg der externe Bahnenfehler in 63 von 64 gepaarten Bewertungen. Beide verlorenen Treffer liegen auf dem neuen Seed 43391. [Hypothese, Kosten, Einzelwerte und Reproduktion](cloud-field/README.md)

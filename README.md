# Regelsuche

[![CI / ciCheck](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml/badge.svg?branch=main)](https://github.com/carstenartur/Regelsuche/actions/workflows/gradle.yml)
[![Coverage](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/coverage/badge.json)](https://carstenartur.github.io/Regelsuche/coverage/)
[![Tests](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/tests/badge.json)](https://carstenartur.github.io/Regelsuche/tests/)
[![Performance](https://img.shields.io/endpoint?url=https://carstenartur.github.io/Regelsuche/dev/bench/badge.json)](https://carstenartur.github.io/Regelsuche/dev/bench/)
[![SBOM](https://img.shields.io/badge/SBOM-CycloneDX-informational?logo=owasp&style=flat)](https://github.com/carstenartur/Regelsuche/dependency-graph/sbom)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.20951900.svg)](https://doi.org/10.5281/zenodo.20951900)

**Mathematik als durchsuchbares Spiel:** Regelsuche erforscht Verfahren zur
symbolischen Suche, zur Wiederverwendung geprüften Wissens und zur Herleitung
effizienterer Rechenpläne. Die Workbench macht mögliche Regelanwendungen,
untersuchte Alternativen und den Weg zum Ergebnis sichtbar. Native mathematische
Verfahren und eigenständig nutzbare Java-SDKs verbinden diese Suche mit
strukturellen Aufgaben, kumulativem Lernen und geprüften Rechenoptimierungen.

[Demo starten](#schnellstart) ·
[Sophie-Germain faktorisieren](#sophie-germain-in-der-workbench-faktorisieren) ·
[Paarsummen optimieren](#einen-ein-pass-algorithmus-aus-einer-paarsumme-herleiten) ·
[Wissenschaftliche Gleichungen aus Messreihen suchen](docs/java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen) ·
[Ergebnisse ansehen](docs/demo-gallery.md) ·
[Ersten Rechenweg untersuchen](#erster-ablauf-einen-rechenweg-verstehen) ·
[Forschungsverfahren und Ergebnisse](#lernen-muss-sich-auf-unbekannten-fällen-auszahlen) ·
[Rechenpläne herleiten](#geprüfte-rechenpläne-herleiten) ·
[Erweitern und integrieren](#in-wenigen-zeilen-erweitern)

**English:** [Start here](docs/start-here.md) · [recorded browser demo](docs/demos/recorded-discovery.html)
(no installation) · [released Java SDK 0.5.4](docs/java-sdk-quickstart.md).
[Verfügbarkeit der mathematischen Funktionen](docs/mathematical-capabilities.md)
trennt Quellcode, Release, Workbench und Consumer-Stand.

## Für wen und wofür?

| Zielgruppe | Unterstützter Einstieg | Ergebnis |
| --- | --- | --- |
| Lernende und Lehrende | Ausdruck eingeben, Herleitungen vergleichen, einen Weg im Replay prüfen | nachvollziehbare Zwischenschritte mit Annahmen; Markdown- oder LaTeX-Export |
| Forschende mit numerischen Messreihen | Aus Eingangsgrößen und Zielwerten Formeln bestimmen, Vorhersagen auf zurückgehaltenen Reihen vergleichen und eine unterscheidende Zusatzmessung planen | [Java-25-SDK im Quellstand](docs/java-discovery-sdk.md#wissenschaftliche-gleichungen-aus-messreihen-suchen) · [LLM-SRBench, Ergebnisse und Grenzen](docs/research/strategies.md#wissenschaftliche-gleichungen-aus-mehreren-messgrößen) |
| Forschende zu symbolischer Suche und Regelwiederverwendung | Suchverfahren und gelernte Strategien auf getrennten Aufgaben unter vergleichbaren Budgets untersuchen | prüfbare Suchpfade, Arbeitsbilanzen und auch negative Ergebnisse |
| Java-Entwicklerinnen und -Entwickler | Regeln, Suchprogramme oder eigene Discovery-Domänen über das SDK einbinden | headless ausführbare Erweiterungen mit expliziten Budgets und Evidence |
| Entwickelnde von Quellcodeanalysen und Refactorings | typisierte Rechenmodelle an das Optimierungs-SDK übergeben | mathematisch geprüfte Kandidaten und Rechenpläne für einen Quelladapter |

Die zentrale Forschungsfrage lautet: **Wann spart die Wiederverwendung gelernter
Regeln auf neuen Aufgaben insgesamt Arbeit, wenn Erwerb, Auswahl, Laden und
Verifikation mitgezählt werden?** Weitere Fragen betreffen die Wahl geeigneter
Darstellungen, die Übertragung gelernter Strukturen und die Ableitung günstigerer
Algorithmen. Die [Forschungsmethodik](docs/research-methodology.md) beschreibt,
wie Aufgaben, Kontrollen, Referenzverfahren und Kostenmodelle diese Fragen
prüfbar machen.

## Schnellstart

Die **Standarddemo läuft ohne externe Infrastruktur**. Sie benötigt weder eine
Datenbank noch einen externen Solver. Im Repository-Verzeichnis mit Docker:

```bash
docker build --build-arg "REGELSUCHE_PREPARATION_REVISION=$(git rev-parse HEAD)" -t regelsuche .
docker run --rm -p 127.0.0.1:8080:8080 regelsuche
```

Danach `http://127.0.0.1:8080/` öffnen. Die Bindung an `127.0.0.1` hält die
Demo lokal; sie verwendet HTTP ohne Anmeldung.

Mit JDK 25 und Maven 3.9.9+ lässt sich die Workbench auch lokal starten:

```bash
mvn --batch-mode --no-transfer-progress -pl app -am -DskipTests package
java --enable-native-access=ALL-UNNAMED \
  -cp "app/target/classes:$(cat app/target/runtime-classpath.txt)" \
  de.regelsuche.App serve --host 127.0.0.1 --port 8080
```

Maven ist das maßgebliche Buildsystem. `mvn test` führt die normalen
JUnit-Tests aus; `mvn package` erzeugt die Distributionen unter `app/target/`.
Das Vollprofil `mvn -Pfull verify` schließt die Container-, Qualitäts- und
Reproduktionsprüfungen ein. Dafür wird zusätzlich Docker benötigt.
[Build- und Modulstand](docs/module-structure.md), [Testing](docs/testing.md)
und die [Zuordnung der Prüfungen zu Maven](docs/maven-verification-migration.md)
beschreiben die jeweiligen Prüfumfänge.

Historische Forschungsarchive werden bei Bedarf aus der Git-Historie
wiederhergestellt. [Archivierung und Wiederherstellung](docs/maintenance/README.md)
erklärt die festen Fundstellen, Prüfsummen und die weiterhin benötigten Testdaten.

Der vollständige Einstieg einschließlich Sicherheitshinweisen und
Fehlerdiagnose steht in [Getting Started](docs/getting-started.md).

## Sophie-Germain in der Workbench faktorisieren

Wähle unter den Demo-Karten **Sophie-Germain faktorisieren**. Die Workbench
erhält `x^4 + 4*y^4` und das Ziel **Faktorisierung**. Aus der Summe zweier
Quadrate konstruiert sie mit allgemeinen Regeln eine Differenz zweier Quadrate
und findet das Produkt `(x^2 + 2*y^2 - 2*x*y)*(x^2 + 2*y^2 + 2*x*y)`.

Die Zusammenfassung zeigt das Ergebnis, **fünf exakt geprüfte Schritte** und
**43.722 logische Arbeitseinheiten**. Wähle am Schritt **Quadrat ergänzen** die Aktion
**Im Replay öffnen**, um genau diese Umformung mit Ausgangs- und Ergebnisform
zu sehen. [Herleitung und Bildschirmaufnahmen](docs/demo-gallery.md#sophie-germain-in-der-workbench-faktorisieren)

![Sophie-Germain-Faktorisierung in der Workbench mit Ausgangsausdruck, Produktform und geprüften Schritten](docs/assets/screenshots/historical-sophie-germain.png)

## Einen Ein-Pass-Algorithmus aus einer Paarsumme herleiten

Öffne auf der Startseite **Berechnung optimieren**. In **Summenschleifen
beschleunigen** ist das Beispiel **Quadrierte Abstände** mit dem Summanden
`(x_i-x_j)^2` vorausgefüllt. Wähle **Algorithmus herleiten**. Aus der
Summe der Werte und der Summe ihrer Quadrate entsteht ein Plan, der jede
Zeile einmal liest. Die Workbench erklärt unter **Herleitung und Prüfung**,
wie sie die Gleichheit der beiden Rechenwege symbolisch prüft.

Für die eingegebenen Werte `2`, `-1` und `5` ergibt die exakte Auswertung
**54**. Die separate Hochrechnung für **100.000 Zeilen** vergleicht
**4.999.950.000 Paare** in der direkten Schleife mit einem Durchlauf.

![Geprüfter Paarsummenplan mit Formel, Hochrechnung und dem exakten Beispielergebnis 54](docs/assets/screenshots/pair-reduction-result.png)

[Weitere Bildschirmaufnahmen und Nachweise](docs/demo-gallery.md) ·
[Bedienablauf](docs/user-workflows.md#summenschleifen-optimieren) ·
[SDK und Nachweis](regelsuche-optimization-sdk/FINITE_SERIES.md#one-pass-pair-reductions)

## Erster Ablauf: einen Rechenweg verstehen

Ein Einstieg für Lernen und Lehren ist die binomische Formel:

1. Im Tab **Workbench** `(x+3)^2` in **Ausdruck** eingeben, als **Ziel**
   **Schulweg** wählen und **Suche starten**. Alternativ die vorbereitete Demo
   **Binomische Formel** starten.
2. Unter **Pfade** die gefundenen Herleitungen vergleichen. **Schulbuch** oder
   **Schritte** zeigt die Umformungen in einer lesbaren Darstellung.
3. Einen Pfad öffnen und unter **Replay** schrittweise abspielen. Dabei die
   hervorgehobenen Änderungen, Regelhinweise und Annahmen prüfen.
4. Unter **Exporte** Markdown für Arbeitsmaterialien oder LaTeX für
   mathematische Texte herunterladen.

Die Demo führt zu `x^2 + 6*x + 9`; der Rechenweg zeigt, wie dieses Ergebnis
entsteht. Weiterführende Tabs erscheinen nach dem ersten Suchlauf oder dem
Start einer Demo. Weitere Abläufe, etwa zum Vergleichen von Ergebnisformen und
zum Prüfen von Regelkandidaten, stehen in [User Workflows](docs/user-workflows.md).
Ein Replay ist eine nachvollziehbare Ableitung, aber nicht automatisch ein
formaler Beweis; dafür gelten die getrennten [Proof-Workflows](docs/proof-workbench.md).

## Was Regelsuche sichtbar macht

| Statt einer Black Box | Regelsuche zeigt |
| --- | --- |
| nur das Endergebnis | alternative Rechenwege und den erkundeten Suchraum |
| einen undurchsichtigen Simplifier-Aufruf | die konkrete Regel an der konkreten AST-Position |
| ungebundene Heuristik | Kosten, Budgets, Pruninggründe und Annahmen |
| eine neu gelernte Abkürzung ohne Herkunft | den expandierbaren primitiven Pfad und seine Lineage |
| einen Solverstatus ohne Artefakte | Obligation, Backend-Ausgabe, Hashes und reproduzierbare Evidence |

Best-First, Beam, `A*`, Monte Carlo und Equality Saturation können auf denselben
expliziten Zuständen und Kanten arbeiten. Die grafische Workbench verbindet
Suchgraph, Pfade, Replay, AST-Regelradar, Kandidaten, Proof-Jobs und Exporte in
einem Ablauf.

![Schema des AST-Regelradars: eine lokale Regelanwendung erzeugt einen neuen vollständigen Ausdruckszustand](docs/assets/ast-rule-radar.svg)

*Schematische Erklärung, kein Suchprotokoll: Ein Ausdruck ist eine Spielposition.
Die Punkte an den AST-Knoten stehen für konkrete Regelanwendungen. Der gewählte
Zug entfernt die Addition von null; eine andere Regel am Potenzknoten erzeugt
einen anderen vollständigen Ausdruck. Position, Bindungen und Ergebnis bleiben
nachvollziehbar.*

## Lernen muss sich auf unbekannten Fällen auszahlen

Regelsuche kann geprüftes Aufgabenwissen über mehrere Generationen aufbauen,
speichern und nach erneuter Prüfung weiterverwenden. Spätere Lernschritte nutzen
dabei tatsächlich das vorherige Wissen. Zwei ausgeführte Entwicklungsversuche
zeigen einen geringeren Gesamtaufwand im jeweils deklarierten logischen
Kostenmodell:

| Versuch | Vergleichsbasis | Kumulatives Wissen einschließlich Erwerb und erneuter Vorbereitung |
| --- | ---: | ---: |
| [512 Aufgaben, drei Wissensgenerationen](docs/research/cumulative-task-knowledge.md#executed-development-observations) | 225.536 Einheiten | 186.706 Einheiten, **17,2 % weniger** |
| [32 Strukturaufgaben, zwei gelernte Fähigkeiten](docs/research/structural-construction-learning.md#executed-development-results) | 506.872 Einheiten | 163.881 Einheiten, **67,7 % weniger** |

Die jeweiligen Vergleichsarme erreichen dieselben Aufgabenerfolge; auch einfache
und erfolglose Fälle bleiben in der Bilanz. Die Ströme verwenden bekannte
Entwicklungsfamilien. Logische Arbeit, Laufzeit und CPU werden getrennt bewertet.
[Vorbereitete Wissenssitzungen und kostenbewusste Selbstverbesserung](docs/prepared-task-knowledge.md)
erweitern den Lebenszyklus um begrenzte Wiederverwendung bereits geprüfter
Generationen und gemessene Übernahmeentscheidungen. Im zugehörigen
[Laufzeitversuch](docs/research/knowledge-lifecycle-improvement-2026-11-07.md)
amortisiert sich der zusätzliche Lernversuch gegenüber der bestehenden
persistenten Sitzung noch nicht.

Der [aktuelle Forschungsstand](docs/discovery-status.md#neuere-rechenpläne-und-lernbefunde)
führt auch die Vergleiche zu Punktänderungen, Rekurrenztransfer und
Beobachtungsplänen. Der [Strategien-Index](docs/research/strategies.md)
verbindet die Befunde einschließlich der Fehlversuche mit Code und Tests.

### Strukturelle Aufgaben und historische Beispiele

Der gemeinsame Aufgabensolver kann eine nichttriviale Faktorisierung oder eine
Darstellung als Summe zweier Quadrate suchen. Für vorgegebene affine
Rekurrenzübergänge werden begrenzte Polynomansätze gebildet; eine unabhängige
Prüfung von Übergangsidentität und Anfangswert sichert die gefundenen Invarianten.
Der [historische Methodenvergleich](docs/research/historical-sympy-comparison-2026-11-06.md)
enthält folgende ausgeführte Ergebnisse:

| Aufgaben | Native Basis | Mit gelerntem Wissen | Referenzverfahren |
| --- | ---: | ---: | ---: |
| Cassini, Pell, Brahmagupta–Fibonacci und Sophie Germain | 4/4 | 4/4 | 4/4 |
| Zehn öffentliche Varianten | 6/10 | 10/10 | 10/10 |

Die vier zusätzlichen Erfolge verwenden gelernte Regeln. Aufgabenfamilien,
Lehr-/Validierungsüberschneidungen, negative Kontrollen und vollständige
Lebenszykluskosten sind im Bericht ausgewiesen. Die Verfahren erhalten Quelle
und Aufgabenziel beziehungsweise Rekurrenz und Anfangszustand; die mathematischen
Ansatzräume werden von der Implementierung bereitgestellt.

### Referenzmessungen für einzelne Verfahrensaspekte

In diesen Vergleichsprofilen dient SymPy als ohne Lizenzgebühren nutzbare
Referenzimplementierung. Andere geeignete Software kann dieselbe methodische
Rolle übernehmen. Untersucht werden die festgelegten Verfahren, Aufgaben und
Messgrößen; die [Forschungsmethodik](docs/research-methodology.md) erläutert die
Auswahl und die Informationsgrenzen.

Im [Polynomvergleich vom 24. November 2026](docs/research/polynomial-runtime-2026-11-24/README.md)
erzielt das [direkte Java-Profil](docs/native-polynomial-simplification.md)
auf den 72 unterstützten Fall-IDs bei 69 dieselbe Operationszahl wie das
feste SymPy-Portfolio und bei drei eine kleinere. Beide nativen Profile
erreichen dieselbe Ergebnisqualität. In drei rotierten Wiederholungen auf vier
CPUs lag die mediane Wandzeit pro Folge bei 1,80 Sekunden für das direkte
Profil, 4,88 Sekunden für die native Basis und 1,91 Sekunden für SymPy.
Eine zweite Messreihe ergab 2,32 Sekunden für das direkte Profil und 2,40
für SymPy. In beiden Reihen war Java in zwei von drei gepaarten Läufen
schneller. Das direkte Profil benötigte 4,16 bis 5,11 CPU-Sekunden und
175 bis 177 MiB Spitzenspeicher, das Referenzportfolio 1,88 bis 2,39
CPU-Sekunden und rund 47 MiB. Der
[frühere Vergleich](docs/research/native-polynomial-parity-2026-11-06.md)
dokumentiert die Ausgangsmessung.

Das zusätzliche Horner-Verfahren konstruiert Darstellungen dünn besetzter
Polynome und prüft ihre exakte Gleichheit mit der Eingabe. Auf den sechs
gemeinsam auswertbaren Programmen der 37 Rosa-Programme sinkt die Summe der
arithmetischen Operationen von 67 auf 41. Das originale Enumo erreicht 61.
Auf zwei weiteren vollständigen Korpusdateien liegen drei von 46 Programmen
im gemeinsamen Fragment. Hier erreicht das neue Verfahren auf einem Programm
eine kleinere Form und auf zwei dieselbe Operationszahl wie Enumo.
[Quellen, Einzelwerte und Laufzeiten](research/benchmarks/enumo-horner-v2/README.md)

Das SDK wertet affine Summen und Maxima über typisierte Indexbereiche aus.
Bei sechs von sieben unveränderten Alpha-Programmen stimmen alle 4.416
Ausgabewerte mit der exakten Referenz und dem vom Originalcompiler erzeugten
C-Code überein. Das frühere Profil konnte ein Programm gemeinsam prüfen.
[SDK-Einstieg und vollständiger Alpha-Vergleich](docs/research/external-polyhedral-affine-v2.md)

Für rationale Polynome kann die native Faktorisierung gefundene Faktoren im
verbleibenden Budget weiter zerlegen und das Gesamtprodukt erneut prüfen. In
38 Kaltstartanfragen stimmten die Faktorgrade einschließlich Vielfachheiten
mit den separat verifizierten SymPy-Ausgaben überein.
[Einzelmessungen und Grenzen der Arbeitsrechnung](docs/research/frozen-polynomial-external-prefixes-2026-11-24/wall-time/refined/README.md)

### Einen gelernten Pfad untersuchen

Bei konsistenter Variablenumbenennung kann eine optionale Sitzung einen
früheren Suchpfad neu binden und prüfen. Bei jeweils 80 Anfragen sank die
gezählte Arbeit auf wiederholten Aufgaben um 12,3 Prozent und auf einer
gemischten Folge um 1,2 Prozent. Neun Treffer betrafen zuvor ungesehene
Eingaben. Auf der gemischten Folge stieg die mediane CPU-Zeit von 180 auf
220 Millisekunden. [Messung und Java-Einstieg](docs/research/variable-renaming-query-path.md)

Auf einem vorab festgelegten Strom von 1.024 neuen Horner- und
Skalarproduktaufgaben löste der Lernsolver bei gleichem Gesamtbudget **646
Aufgaben**, die primitive Suche **642**. Training, Modellvorbereitung, Suche
und unabhängige Prüfungen sind eingerechnet. Für alle 1.024 Aufgaben sank der
Aufwand von 834.410 auf 823.252 logische Einheiten (1,34 Prozent). Im ersten,
kürzeren Versuch lösten beide 128 von 128 Aufgaben.
[Versuchsplan, Vergleichsarme und Rohdaten](docs/research/prospective-amortization/README.md)

Eine gemeinsame Knotenzählung erhöhte auf demselben Aufgabenstrom die Zahl
der Lösungen auf **708**, ohne Lernregeln waren es **699**. Bei 1.024 neuen
Summen benachbarter Rechteckflächen blieb die primitive Faktorisierung vorn.
Sie löste unter der vorab festgelegten Budgetgrenze alle **1.024** Aufgaben,
der optimierte Lernsolver **678**. Alle fünf Varianten lieferten für jede
Rechtecksumme denselben Beweis aus primitiven Faktorisierungsschritten.
[Transferstudie und beide Vergleichsrechnungen](docs/research/prospective-interval-transfer/README.md)

Mit günstigerer unabhängiger Beweisprüfung und denselben sieben Lernregeln
stieg die Zahl der rechtzeitigen Lösungen auf dem Horner-/Skalarproduktstrom
von **708 auf 720**. Beim Abschalten der Lernregeln sank sie auf **698**.
Über alle 1.024 Aufgaben sparten die Regeln 21.948 Arbeitseinheiten. Eine neu
trainierte Regelwahl erreichte **510** rechtzeitige Lösungen.
Bei zwei weiteren, vorab festgelegten Familien löste sie **256 von 512**
Interpolationen und **192 von 512** Kreisidentitäten. Die primitive Suche
erreichte **352** und **320**. In keiner der neuen Beweisketten kam eine der
sechs frisch erlernten Taktiken zum Einsatz.
[Versuch, Einzelbeispiele und unabhängige Prüfung](docs/research/prospective-tactic-transfer/README.md)

Eine primitive Suche mit `solveWithSharedNodeCounts(task)` bezahlt die Größe
eines unveränderten Ausdrucks einmal für Zustandsbewertung und Zielprüfung.
Auf dem Horner-/Skalarproduktstrom kamen **861 statt 642** Lösungen ins Budget.
Bei zwei neuen Familien stieg die Zahl von **352 auf 384** und von **448 auf
480**. Die aus früheren Beweisen gewonnenen 14 Regeln kosteten mit engeren
Prüfbudgets **41,8 % weniger** im Erwerb. Die gelernte Auswahl schaltete bei
keiner der 1.024 neuen Aufgaben den Regelmatcher ein. Sie erreichte **379 und
480** rechtzeitige Lösungen.
[Regelherkunft, zehn Vergleichsverfahren und eigenständige primitive Referenz](docs/research/prospective-retained-tactics/README.md)

Eine aus 26 eigenen Beweisen gelernte **Reihenfolge primitiver Regeln**
bringt auf demselben gemischten Strom **1.011 von 1.024** Lösungen ins
Budget. Dieselbe Suche mit fester Reihenfolge erreicht **965**, die
verzweigte Suche mit Teilbaumzählung **931**. Ab Aufgabe 345 sind Erwerb
und Laden gegenüber der festen Reihenfolge dauerhaft bezahlt. Auf 256
neuen quadrierten Residuen erreichen beide Reihenfolgen **208**. Hier
gewinnt die bisherige primitive Suche mit **224**. Der getrennt geprüfte
lokale Lernregelmatcher erreicht ebenfalls **208** und lässt auf diesen
Aufgaben keine Lernregel zu.
[Prospektiver Test, Amortisation und vollständige Beweise](docs/research/prospective-local-tactics/README.md)

Eine zusätzliche **Verfahrenswahl** nutzt die bereits bezahlten Trainingsbeweise.
Mit 409 Einheiten Zusatzaufwand für den Erwerb erreicht sie **1.003 von 1.024**
auf dem gemischten Strom und **224 von 256** auf den quadrierten Residuen.
Die durchgehend benutzte gelernte Reihenfolge erreicht **1.011 und 208**.
Auf **512 neuen dreistufigen Determinanten** löst die feste gelernte
Reihenfolge **352** Aufgaben, die Suche mit ungelernter Reihenfolge **341**.
Die günstigere Verfahrenswahl erreicht dort ebenfalls 341. Ein auf 32 Paaren
trainierter Selektor kommt mit höherem Aufwand auf dieselben 352 wie die
feste gelernte Reihenfolge.
[Auswahlregel, Kosten und einzelne Beweise](docs/research/prospective-method-selection/README.md)

Der qualifizierte autonome Walkthrough bildet aus targetfreien Beobachtungen
einen parametrisierten Kandidaten, trennt Kandidatenbildung und Prüfung und
misst anschließend die Wiederverwendung auf zurückgehaltenen Aufgaben. Im hier
gezeigten öffentlichen Entwicklungsfall erreichen inzwischen beide Varianten
die verlangte Zieldarstellung:

| Variante | Ziel erreicht | Untersuchte Zustände | Umformungen |
| --- | --- | ---: | ---: |
| Verbesserte Basis | ja | 26 | 3 |
| Mit gelernter Regel | ja | 3 | 1 |

![Konkrete gelernte Regel und dieselbe zurückgehaltene Aufgabe: beide Varianten erreichen die Zieldarstellung; die versionierte Grafik zeigt ihre tatsächlichen Pfade und Zustandszahlen](docs/generated/autonomous-discovery-walkthrough-exact-state-v4/representative-search.svg)

*Hier wird die gelernte Regel mit `A = 20` und `x = i*j + k` wiederverwendet.
Gesucht ist eine bestimmte syntaktische Zieldarstellung, nicht irgendein
äquivalenter Ausdruck. Die Zahlen vergleichen untersuchte Zustände, keine
Laufzeiten. Erwerb, Auswahl, Laden und Nachweisprüfung sind damit noch nicht
wirtschaftlich bilanziert. Der bekannte Entwicklungsfall zeigt Instanztransfer;
ein unberührter Finaltest und eine vollständige Laufzeitbilanz gehören zu
getrennten Versuchsprotokollen.*

Die vollständige Fallserie, Kandidaten-Lineage, Hashbindung und unabhängige
Prüfung stehen im [Autonomous Discovery Walkthrough](docs/autonomous-discovery-walkthrough.md).
Das ist projektinterne, symbolisch geprüfte Wiederverwendung — **keine
Behauptung externer mathematischer Neuheit**.

In der Workbench gelangst du über **Regeln lernen und vergleichen** zum
[aufgezeichneten Vergleich](docs/demo-gallery.md#eine-gelernte-regel-im-vergleich).

Frühere, separat eingefrorene Lernversuche behalten ihre eigenen Ergebnisse.
Die verlinkten Berichte enthalten Versuchsaufbau, Herkunft, Vergleichszeilen
und Reproduktionswege:

| Lernpfad | Beobachtung und Grenze |
| --- | --- |
| [Vorlagen aus verifizierten Polynomspuren](docs/trace-derived-polynomial-plans.md) mit [Auswahl auf getrennten Trainingsaufgaben](docs/finite-polynomial-strategy-selection.md) | Jede Anwendung löst ihre Koeffizienten neu und prüft ihre Schritte erneut. Herkunft, Anwendbarkeit und Trainingsausschlüsse bleiben erhalten. Beispiele derselben quadratischen Familie belegen noch keinen Transfer auf andere Familien oder allgemeinen Effizienzgewinn. |
| [Verzweigende Regelfolgen](docs/trace-strategy-transfer.md) aus zielausdrucksfreien Suchwegen | Der Vergleich auf neuen Zusammensetzungen mit denselben Einzelregeln und veränderter Regelreihenfolge liefert gleiche Ergebnisse bei **mehr Sucharbeit** mit dem gelernten Programm. Die HTML-Demo zeigt jeden primitiven Schritt und alle Vergleichszeilen. |
| [Gezielte Fortsetzung gelernter Strategien](docs/conditional-strategy-dispatch.md) | Auf getrenntem TRAIN wird gelernt, wann einmal kompilierte Fortsetzungen bereits erzeugter erster Schritte nützlich sind. Auf 288 neuen Entwicklungsaufgaben fallen bei gleicher Ergebnisqualität **1,4 % weniger gezählte Anwendungsarbeit als bei der starken Greedy-Kontrolle** an. Die einmaligen Lernkosten sind noch nicht eingespielt; irreführende Hinweise und teurere Einzelfälle bleiben sichtbar. |

Die [Regelbildung prüft kürzere primitive Wege](docs/primitive-trace-minimality.md),
bevor sie eine Umformungsfolge übernimmt. Ein beobachteter 20-Schritt-Umweg darf
dadurch keinen Wert von 20 erhalten, wenn zwei Schritte genügen. Ungeklärte
Minimalität führt zur Ablehnung; Nachweise und Prüfkosten werden gespeichert.

## Darstellungen wählen, übertragen und unabhängig prüfen

Für rationale lineare Systeme kann Regelsuche unabhängige Gleichungsblöcke
bereits aus der Quelle erkennen und getrennt lösen. Ein begrenzter Lerner
gewinnt die Auswahlbedingung aus überprüften Trainingsläufen. Die
[Browserdemo](docs/representation-transfer-demo.md) zeigt beide Wege, den
eingefrorenen Transfervergleich und exportierbare Nachweise.

Im aktuellen öffentlichen Entwicklungssatz spart die feste automatische
Darstellungswahl rund 6 % gezählte Arbeit einschließlich zusätzlicher
Prüfverfahren. Das Lernen bringt gegenüber dieser festen Auswahl noch
keinen zusätzlichen Kostenvorteil. Alle Trainingskosten und negativen
Kontrollen stehen im [vollständigen Vergleich](docs/representation-strategy-transfer.md).
Die [Ursachenanalyse](docs/representation-learning-diagnosis.md) zeigt: Die feste
Regel wählt bereits durchgehend den günstigsten gemessenen Weg. Gelernt wird
hier eine Auswahlbedingung; mathematische Verfahren sind schon vorgegeben.
Der installierbare [Python-Client](docs/python-client.md) prüft die vollständigen
rationalen Lösungsmengen unabhängig vom Java-Server.

## Ein früherer Sophie-Germain-Suchlauf

Der archivierte Algebra-Lauf zur selben Eingabe hält die untersuchten
Zustände, die vorbereitende Brückenregel, das gebildete Makro und dessen
Wiederverwendung fest. Sein Suchgraph wird aus der kanonischen Evidence
erzeugt.

[Suchgraph zur Detailinspektion in voller Größe](docs/generated/discovery/sophie-germain/search-space.svg) ·
[Evidence dieses Laufs](docs/generated/discovery/sophie-germain/evidence.json) ·
[Galerie mit Ergebnissen](docs/demo-gallery.md) ·
[domänenbewusste Polynomfaktorisierung](docs/domain-aware-polynomial-factorization.md)

## Geprüfte Rechenpläne herleiten

Die Paarsumme ist ein sichtbarer Einstieg in einen größeren Optimierungsbereich.
Der mathematische Kern und das [Optimierungs-SDK](regelsuche-optimization-sdk/README.md)
bieten zusätzlich folgende begrenzte Modelle und unabhängige Prüfungen:

| Rechenmodell | Abgeleiteter Plan |
| --- | --- |
| Polynomsummen mit einer zur Laufzeit bekannten Anzahl | Newton-/Binomialdarstellung; exakte verschachtelte, periodische und stückweise Komposition |
| Rationale Summen im unterstützten Fragment | Teleskopieren mit Prüfung der Polstellen im gesamten Iterationsbereich |
| Affine und gekoppelte lineare Zustände | geprüfte Übergangsmatrix und binäres Potenzieren, etwa für geometrische Summen und Rekurrenzen |
| Rollende Paarsummen | inkrementelle Einfüge-/Entfernungsschritte auch für asymmetrische Polynome |
| Geordnete und gefilterte Tupel | skalare, Hash- oder Bereichszusammenfassungen entsprechend den Schlüsselbedingungen |
| Geeignete Potenzen und Inverse | Gruppierung, Herausziehen unveränderlicher Teile und Batch-Inversionspläne |

[Summen und Iterationen](regelsuche-optimization-sdk/FINITE_SERIES.md) beschreibt
Definitionsbereiche, Budgets und Grenzen. Für
[Batch-Inversion](regelsuche-optimization-sdk/FINITE_SERIES.md#batch-inversion-plans)
prüft der Kern auch die Zuordnung jedes einzelnen Ergebnisses. Die
[Standalone-CLI für gezählte Summen](regelsuche-optimization-sdk/README.md#standalone-counted-sum-cli)
macht einen Teil dieser Verfahren über einen begrenzten JSON-Vertrag zugänglich.

Feste Iterationen, Paar- und geordnete Reduktionen sowie Inversionspläne verwenden
den gemeinsamen Suchpfad. Laufzeitgebundene Reihen und lineare Iterationen besitzen
zusätzliche SDK-Schnittstellen. Ein Quelladapter prüft die konkrete
Zahlensemantik, Seiteneffekte, Ausnahmebedingungen und die Übereinstimmung des
erzeugten Programms mit dem mathematisch geprüften Plan. Das
[Zusammenspiel mit Sandbox](#zusammenspiel-mit-sandbox) ordnet diese Aufgaben zu.

## Herleitungen mit Literatur verknüpfen

Regelrevisionen und einzelne Herleitungsschritte können zitierfähige Quellen
tragen. Das Replay zeigt freigegebene Bezüge; Markdown- und LaTeX-Exporte führen
die verwendeten Fundstellen auf. Herkunft einer Regel, ein verwendetes Lemma und
nachträglich gefundene Vorarbeit bleiben unterscheidbar.

Die private Literaturprüfung bindet ihre Bewertung an einen gespeicherten
Kandidaten. Der optionale Abruf über TheoremSearch ist standardmäßig ausgeschaltet;
bei aktivierter Funktion wird der konkrete Suchtext vor dem Absenden angezeigt.
Suchtreffer und die geprüfte Zuordnung einer Fundstelle haben getrennte Status.
[Literaturreferenzen und Vorarbeitsprüfung](docs/literature-references.md)

## Repräsentationsbrücken öffnen neue Mathematikbereiche

Regelsuche behandelt geeignete Gleichungssysteme nicht nur als Listen skalarer
Zeilen. Mit explizit deklarierten Rollen kann beispielsweise

```text
a*x + b*y = lambda*x
c*x + d*y = lambda*y
```

als Eigenproblem `A*v = lambda*v` erkannt, in die exakte Koeffizientenmatrix

```text
[[a-lambda, b],
 [c, d-lambda]]
```

überführt und bis `det(A - lambda*I) = 0` weitergeführt werden. Variablennamen
allein erzeugen keine physikalische Interpretation. Siehe
[Symbolische Gleichungssysteme und Eigenprobleme](docs/symbolic-eigenproblem-representation.md).

Die Workbench bietet außerdem **Alternative Darstellungen** mit aus der Quelle
gewonnenen Matrixprodukten, unabhängigen Blöcken und expliziten Operatorregeln.
Jede bestätigte Alternative behält die Variablenreihenfolge und einen exakten
Replay aller Quellzeilen. Nachweise lassen sich exportieren und nach einem
Neustart erneut prüfen. Siehe [Matrix- und Operatorvorbereitung](docs/matrix-operator-preparation.md)
für Profile, CLI, Grenzen und reproduzierbare Vergleichsnachweise.

## In wenigen Zeilen erweitern

### Eine mathematische Regeldatei

Regeln, Makros und Aktivierungsprofile können in einer kleinen DSL beschrieben
werden:

```text
rule difference_of_squares:
  pattern: A^2 - B^2
  replace: (A - B) * (A + B)
  direction: forward
  priority: 5
  tags:
    - factorization
  explanation: "Erkennt die Differenz zweier Quadrate."
```

Die Regel erscheint anschließend wie eine eingebaute Regel im Suchgraphen,
Replay und AST-Regelradar. Bedingungen, Profile, Import, Export und Debugging
beschreibt die Seite [Regeldateien](docs/rule-files.md).

### Eine Suchstrategie als typisiertes Java-Programm

Vorhandene Engines lassen sich ohne zweite Suchimplementierung kombinieren:

```java
import static de.regelsuche.search.program.RewritePrograms.*;
import de.regelsuche.search.program.RewriteProgram;

RewriteProgram strategy = firstApplicable(
    source(macroEngine),
    sequence(
        source(normalizationEngine),
        source(factorizationEngine)
    ),
    source(ordinaryRuleEngine)
).named("learn-or-derive");
```

Die Methoden und Engine-Objekte bestimmen das Verfahren. `named(...)` vergibt
nur die Wurzelkennung für Tracing und Evidence; die übrigen Knotenkennungen
entstehen deterministisch aus ihren Positionen. Es gibt keine Verfahrenssuche
über Zeichenfolgen. Bevorzugte Regeln werden ebenfalls als Objekte mit
`preferRules(normalizationRule, factorizationRule)` übergeben.

`Require`, `Prioritize` und `Prune` bleiben getrennte Operationen; Tracing kann
Kandidaten, verworfene Alternativen und reale Kürzungen sichtbar machen. Details
stehen unter [Java-internal Rewrite Programs](docs/java-rewrite-programs.md),
[typsichere Java-Integration](docs/type-safe-java-integration.md) und
[Plugin-API](docs/plugin-api.md).

### Installierte Discovery-Erweiterungen (Quellstand)

Die App kann authentifiziert installierte SPI-v2-Domänen mit einer bestehenden
Package-Konfiguration auflisten und ausführen:

```text
domains installed --config /absolute/package-config.json list
domains installed --config /absolute/package-config.json run provider-id domain-id@revision campaign-id seed.txt evidence.json [small|tiny]
```

Ein aktueller Authority-Snapshot bleibt bis zum kanonischen Evidence-Export
gebunden; Provider-, Contributor- und Installationsherkunft bleiben unterscheidbar.
Die Auswahl verwendet Provider-ID und exakte Domänenrevision. Der
[SDK-Leitfaden](docs/java-discovery-sdk.md#installierte-spi-v2-domänen-ausführen-aktueller-quellstand)
beschreibt Konfiguration, Budgets, Exitcodes und Java-Vertrauensgrenzen. Dies ist
keine rückwirkende Erweiterung veröffentlichter SDK-ZIPs. Workbench/HTTP, v1-Runtime
und Datenpakete bleiben eigenständige Migrationsschritte; signierter Code ist
weder sandboxed noch mathematisch autorisiert.

### Eigene Discovery-Domänen mit dem Java-SDK

[Java-Quickstart](docs/java-sdk-quickstart.md), [Domain-Tutorial](docs/java-sdk-domain-tutorial.md)
und [API-Vertrag](docs/java-sdk-api-policy.md) führen vom ersten Consumer zur eigenen
Domäne. Regel-Plugins verwenden das eigenständige `regelsuche-plugin-api`;
Provider-Evidence bindet die beobachteten Artefaktbytes.

Das headless nutzbare Java-25-SDK lässt eigene Zustände, Übergänge,
Gegenbeispielsuchen und Zertifikate in normalem Java definieren, ohne Webserver
oder Persistenz einzubinden. So sieht ein Lauf im
[eigenständig gebauten Folgenbeispiel](examples/external-consumers/geometric-sequence-domain-java25/README.md)
aus; der dort enthaltene Provider definiert die Domäne:

```java
import static de.regelsuche.sdk.discovery.DiscoveryRunAssertions.assertThat;
import de.regelsuche.sdk.discovery.DiscoveryBudgets;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import example.GeometricSequenceDomainProvider;
import example.GeometricSequenceDomainProvider.Input;
import java.util.List;

var input = new Input(List.of(2L, 4L, 8L, 16L), List.of(32L, 64L), 6);
var run = RegelsucheDiscovery
    .forDomain(GeometricSequenceDomainProvider.typedDomain())
    .campaign("external-geometric-sequence-demo")
    .seed("powers-of-two", input, "external-java25-example")
    .budget(DiscoveryBudgets.small())
    .run();

assertThat(run).isConfirmed().hasContentAddressedEvidence();
System.out.println(run.selectedCandidate().orElseThrow().multiplier()); // 2
```

Der Eingabetyp ist an die Domäne gebunden. Ein String-Payload oder ein Eingabeobjekt
einer anderen Domäne passt nicht auf diesen Java-Einstieg. Der domäneneigene Codec
übernimmt die bestehende Seed-Serialisierung; freie Kampagnen- und Herkunftsnamen
bleiben Texte. Details zu Importgrenzen und Migration stehen unter
[typsichere Java-Integration](docs/type-safe-java-integration.md).

Der Lauf sucht den Multiplikator aus den beobachteten Werten, behält
Gegenbeispiele und prüft den Kandidaten getrennt an den zurückgehaltenen Werten.
`CONFIRMED` gilt für diesen endlichen Prüfbereich, nicht als Beweis einer
allgemeinen Aussage über unendliche Folgen. Das vollständige Beispiel testet
auch `REFUTED`, `BUDGET_EXHAUSTED` und das Laden über `ServiceLoader`.

[Java Discovery SDK](docs/java-discovery-sdk.md) erklärt Builder, Budgets,
Assertions und Provider-SPI. Das **SDK 0.5.4 ist auf Maven Central veröffentlicht**:
[GitHub Release vom 2. Dezember 2026](https://github.com/carstenartur/Regelsuche/releases/tag/v0.5.4).
Der [Java-Quickstart](docs/java-sdk-quickstart.md) führt über das vollständige
[Maven-Beispiel](examples/external-consumers/hello-rule-java25/) zum ersten
geprüften Ergebnis. Seine Standardkonfiguration verwendet den Namespace
`io.github.carstenartur`; Java-Importe bleiben unter `de.regelsuche`.
Die API-Revisionen und Grenzen stehen im [API-Vertrag](docs/java-sdk-api-policy.md).
`main` entwickelt `0.5.5-SNAPSHOT`. Die [Änderungen seit 0.5.4](docs/releases/0.5.5.md)
fassen die neuen Suchverfahren und ihre Messergebnisse zusammen.
Die [Verfügbarkeitsmatrix](docs/mathematical-capabilities.md)
trennt veröffentlichte APIs von neueren Quellfunktionen. Der [eigenständige
Maven-Consumer](examples/external-consumers/checked-math-java25/) enthält
20 geprüfte Programme und 25 Tests, unter anderem zu Reaktionsnetzen,
Informationsmessungen, Signalen, Quantenzuständen und Netzwerktopologien.
Ein weiteres Beispiel führt Messplanung, Codebuchsuche, Edit-Indizes und lokale
Sensortests aus. [Modelle und Messwerte](docs/research/finite-discovery-designs.md)
Die vollständige Sammlung verwendet zusätzlich APIs nach 0.5.4 und benötigt
den Quellbuild oder ein späteres SDK-Archiv mit diesen APIs und Beispielen.

### Zusammenspiel mit Sandbox

[Sandbox](https://github.com/carstenartur/sandbox) verbindet die mathematische
Suche mit Java-Quellcode. Regelsuche verantwortet die Suche nach Kandidaten und
deren unabhängige mathematische Prüfung im unterstützten numerischen Bereich.
Der Sandbox-Adapter verantwortet Java-AST und Extraktion, die Behandlung von
Effekten und Quellkontext sowie Quelltextänderungen mit Vorschau, Anwenden und
Rücknahme. Vor dem Anwenden muss er die Aktualität von Quelle und Umgebung prüfen.

Die Schnittstelle und ihre Grenzen stehen im
[Integrationsvertrag für Quelladapter](docs/java-optimization-sdk-integration.md)
und im [Java-Optimierungs-SDK](regelsuche-optimization-sdk/README.md).
Nicht unterstützte Effekte oder ungeprüfte Kandidaten autorisieren keine
Quelltextänderung; die Qualifikation einer SDK-Version allein belegt noch nicht
die Abnahme ihrer konkreten Kombination mit dem Sandbox-Adapter.

## Implementierte Bausteine

| Bereich | Gegenwärtiger Stand | Vertiefung |
| --- | --- | --- |
| Suchraum und Erklärung | mehrere Suchverfahren, explizite Zustände und Kanten, Pfade, Replay und Exporte | [Search Intelligence](docs/search-intelligence.md) |
| Lokale Regelanwendung | positionsbezogene Kandidaten, Bindungen, Annahmen, Vorschau und Suchstatus | [AST-Regelradar](docs/ast-rule-radar.md) |
| Regelvorbereitung | gemeinsamer opt-in DIRECT-/SAFE-V4-Pfad in CLI und Workbench, lokale Guards, typisierte und gelernte Autoritäten | [Öffentliche Produktqualifikation](docs/safe-runtime-product-qualification.md) |
| Lernen und Wiederverwendung | kumulative geprüfte Wissensgenerationen, Persistenz, vorbereitete Sitzungen und kostenbewusste Übernahmeentscheidungen | [Kumulatives Aufgabenwissen](docs/research/cumulative-task-knowledge.md) und [Wissenssitzungen](docs/prepared-task-knowledge.md) |
| Zahlen | exakte Ganzzahlen, Dezimalwerte und Brüche in AST, Matching und numerischen Umformungen | [Exakte Zahlensemantik](docs/exact-numeric-ast.md) |
| Polynome | exakte `Z[x]`-/`Q[x]`-Repräsentation, native univariate Faktorisierung, Vorschlagsadapter und unabhängige Produktprüfung | [Polynomfaktorisierung](docs/domain-aware-polynomial-factorization.md) |
| Gleichungssysteme | exaktes `A*x=b`, Blockzerlegung, RREF, Lösungsklassifikation und explizite Eigenproblemrollen | [Representation Bridges](docs/equation-system-matrix-representation.md) |
| Strukturelle Aufgaben und Rekurrenzen | quellengestützte Konstruktionen, geprüfte Faktorisierungen und Quadratsummen sowie Invarianten vorgegebener Rekurrenzübergänge | [Strukturprofile](docs/research/structural-construction-learning.md) und [historische Aufgaben](docs/research/historical-sympy-comparison-2026-11-06.md) |
| Rechenoptimierung | typisierte numerische Pläne, endliche Summen, Paar-/Fenster-/Tupelreduktionen und Inversionspläne | [Optimierungs-SDK](regelsuche-optimization-sdk/README.md) und [Iterationsmodelle](regelsuche-optimization-sdk/FINITE_SERIES.md) |
| Proof | versionierte Obligationen, Z3/cvc5, optional Lean sowie getrennte Job- und mathematische Status | [Proof Workbench](docs/proof-workbench.md) |
| Erweiterungen | Regeldateien, Knowledge Packs, Java-Plugins, Makros und typisierte Rewrite-Programme | [Extension System](docs/extension-system.md) |
| Discovery-SDK | eigene Java-Domänen, fluente Fassade, Budgets, Assertions und externer ServiceLoader-Consumer | [Java Discovery SDK](docs/java-discovery-sdk.md) |
| Literatur und Herkunft | versionierte Quellenzuordnungen, Bezüge im Replay und Export sowie private Vorarbeitsprüfung | [Literaturreferenzen](docs/literature-references.md) |
| Reproduzierbarkeit | kanonische JSON-Artefakte, Manifeste, Hashes, Containerläufe und unabhängige Verifier | [Scientific Reproducibility](docs/scientific-reproducibility.md) |

Nicht jede implementierte Fähigkeit ist bereits als allgemeines
Workbench-Defaultprofil qualifiziert. Der datierte Stand mit ausgeführten und
noch offenen Prüfungen steht in [Discovery- und Forschungsstatus](docs/discovery-status.md).

Der öffentliche DIRECT-/SAFE-V4-Vergleich umfasst 14 festgelegte Fälle über die
installierte CLI und den Workbench-Endpunkt. Er erhält zwei zusätzliche
SAFE-Hauptregeln und alle gemeinsamen DIRECT-Kandidaten. Die 112 kanonischen
Analyse-/Replay-Aufzeichnungen stimmen überein; unabhängiges frisches Replay
prüft sie erneut. SAFE bleibt **opt-in**: acht von 69 sichtbaren Regeln werden
selektiert, und SAFE verbraucht in diesem Korpus 4587 statt 1811 logische
Arbeitseinheiten. Das ist keine allgemeine Vollständigkeits- oder
Geschwindigkeitsaussage. [Kriterien, Ergebnisse und Reproduktion](docs/safe-runtime-product-qualification.md)
benennen die Grenzen sowie die noch erforderliche vollständige CI-Evidenz.

## Discovery evidence

Regelsuche hält exemplarische Discovery-Läufe als generierte, nachvollziehbare
Evidence fest. Die Beispiele belegen Suchpfade, Bridge-Bildung und
Makrowiederverwendung; sie sind keine Behauptung externer mathematischer Neuheit.

| Scenario | Bridge | Macro learned | Macro reused | Evidence |
|---|---:|---:|---:|---|
| Complete square | yes | yes | yes | [regelsuche.discovery-evidence/v1#sha256:76d9396b1caec0d1510ff9d0c1f08dbe3441f8f526f11882456e1f7eb77fed17](docs/generated/discovery/complete-square/evidence.json) |
| Sophie-Germain | yes | yes | yes | [regelsuche.discovery-evidence/v1#sha256:2d55b4073625adf9dee6d6567be4ed18bc5d953c9da0d30cb79559f762ffd9a6](docs/generated/discovery/sophie-germain/evidence.json) |

`Sophie-Germain` bezeichnet hier die eingefrorene historische Szenario- und
Evidence-Identität. Neue allgemeine Discovery-Profile verwenden für den
unterstützten Quartikbereich den semantischen Syntheseoperator; der frühere
benannte Bridge bleibt nur zur Reproduktion und Ablation erhalten.

Die [Galerie](docs/demo-gallery.md) zeigt Aufnahmen aus der laufenden Workbench
und verlinkt die [generierten Algebra-Suchläufe](docs/generated/discovery/gallery.md)
mit Suchgraphen und kanonischen Nachweisen.

<!-- capability-status:start -->
## Verifizierter Capability- und Claim-Status

Die folgende Kurzmatrix wird aus den kanonischen Release-, Domain-, Trust- und Runtime-Verträgen erzeugt. Die vollständige Matrix mit Evidence-Roots steht in [`capability-status.md`](docs/generated/capability-status.md).

| Capability | Status |
|---|---|
| `AUTONOMOUS_CAMPAIGN` | `QUALIFIED` |
| `DOMAIN_GENERIC_DISCOVERY` | `QUALIFIED` |
| `EXTERNAL_NOVELTY_REVIEW` | `BLOCKED` |
| `FORMAL_PROOF_OF_RETAINED_CANDIDATE` | `NOT_EVALUATED` |
| `PLUGIN_ARTIFACT_TRUST` | `IMPLEMENTED` |
| `PLUGIN_INDEX_AUTHENTICATION` | `IMPLEMENTED` |
| `PLUGIN_TRUST_STATE_REVISIONS` | `IMPLEMENTED` |
| `PROMOTION` | `NOT_EVALUATED` |
| `PUBLIC_EVIDENCE` | `NOT_EVALUATED` |
| `PUBLIC_PLUGIN_DISTRIBUTION` | `BLOCKED` |
| `SAFE_PREPARATION_PRODUCT` | `EXPERIMENTAL` |

`QUALIFIED` autorisiert nur den jeweils benannten Claim. Externe mathematische Neuheit, formaler Beweis, Promotion und Public Evidence werden nicht aus einem anderen erfolgreichen Profil abgeleitet.
<!-- capability-status:end -->

Die Zeilen bewerten die jeweils gebundenen Profile und Kandidaten. Beispielsweise
bezieht sich `FORMAL_PROOF_OF_RETAINED_CANDIDATE` auf den benannten gespeicherten
Produktionskandidaten; die exakten Polynom- und Rekurrenzprüfungen haben eigene
Nachweise. Sucherfolg, Validierung, formaler Beweis, Projekt-Neuheit, externe
Neuheit und Veröffentlichung besitzen getrennte Freigaben.

## Systemmodell

```mermaid
flowchart LR
    input[Ausdruck / Research Brief] --> ast[AST und Annahmen]
    ast --> rules[Regelinventar und anwendbare Züge]
    rules --> search[Suche / Equality Saturation]
    search --> paths[Pfade, Kandidaten und Lineage]
    paths --> validate[Validation / Counterexamples / Proof]
    validate --> evidence[Kanonische Evidence und Exporte]
```

Der mathematische Kern bleibt von Web, Datenbanken und GitHub Actions getrennt.
Die exakten Modulgrenzen und erlaubten Abhängigkeitsrichtungen sind in
[Architektur](docs/architecture.md), [Modulstruktur](docs/module-structure.md)
und [Dependency-Regeln](docs/dependency-rules.md) dokumentiert.

## Optional: Full Mode

Docker Compose ist **nur optional** und **keine Voraussetzung** für die
Standarddemo. Der Full Mode ergänzt PostgreSQL, Hibernate ORM/Search,
persistente Volumes und optional Neo4j-Provenienz:

```bash
docker compose up --build
```

Das optionale Neo4j-Profil startet mit:

```bash
docker compose --profile neo4j up --build
```

Details und Produktionsgrenzen stehen in
[Persistenz und Full Mode](docs/persistence.md).

## Betriebsmodi

| Modus | Zweck | Start |
| --- | --- | --- |
| Standarddemo | lokale Workbench ohne externe Infrastruktur | `docker run` oder Maven-Paketierung und `App serve` wie im Schnellstart |
| Full Mode | PostgreSQL, Hibernate ORM/Search und optionale Neo4j-Provenienz | `docker compose up --build` |
| Proof-Image | Z3 und cvc5; Lean optional | `Dockerfile.proof` |
| Forschungsreproduktion | Evidence- und Containerverträge aus dem Checkout | `mvn -Pfull verify` und die dokumentierten Maven-Qualifikationsprofile |

Die lokale Demo verwendet HTTP ohne Anmeldung. Für externe Erreichbarkeit sind
authentifiziertes TLS, eigene Zugangsdaten und eine geeignete Betriebsumgebung
erforderlich.

Die ungebundene Variante `docker run --rm -p 8080:8080 regelsuche`
veröffentlicht die Demo auf allen Host-Interfaces. Sie ist für die lokale
Standarddemo nicht empfohlen und nur in bewusst isolierten Umgebungen sinnvoll.

## Verifikation aus einem Checkout

Die Test- und Evidence-Logik liegt im Repository, nicht in GitHub Actions:

```bash
mvn --batch-mode --no-transfer-progress test
mvn --batch-mode --no-transfer-progress -Pfull verify
mvn --batch-mode --no-transfer-progress -Pfull,sdk-release,web-workbench-image verify
```

Der letzte Befehl entspricht dem vollständigen Produktjob der CI. JMH,
SymPy, Git-freie Quellen und die spezialisierten Studien besitzen eigene
Maven-Prüfprofile und getrennte CI-Jobs. Die Abschlussprüfung übernimmt die
aktuell erzeugten Maven-Berichte. [Testing](docs/testing.md) beschreibt diese
Profile, ihre Voraussetzungen und die fokussierten Prüfungen.

## Dokumentation nach Zielgruppe

- [Forschungsnotizen und Preprints](https://carstenartur.github.io/Regelsuche/forschungsnotizen/) mit Belegen und Prüfstand.
- [Silverbox: technischer Bericht](https://doi.org/10.5281/zenodo.25021937) mit Modellgleichung,
  Koeffizienten, freier Simulation und Reproduktionsanleitung;
  [PDF im Repository](docs/research/silverbox/technical-report-v1.pdf).
- **Nutzung:** [Getting Started](docs/getting-started.md),
  [Web-Workbench](docs/web-workbench.md),
  [User Workflows](docs/user-workflows.md),
  [Demo Gallery](docs/demo-gallery.md)
- **Forschung und Evidenz:** [Discovery-Status](docs/discovery-status.md),
  [Forschungsmethodik](docs/research-methodology.md),
  [kumulatives Aufgabenwissen](docs/research/cumulative-task-knowledge.md),
  [historische Methodenvergleiche](docs/research/historical-sympy-comparison-2026-11-06.md),
  [Autonomous Discovery Walkthrough](docs/autonomous-discovery-walkthrough.md),
  [Discovery Evidence](docs/discovery-evidence-v1.md),
  [Generational Rule Mining](docs/generational-rule-mining.md),
  [Polynomfaktorisierung](docs/domain-aware-polynomial-factorization.md),
  [Benchmarks](docs/discovery-benchmarks.md),
  [Scientific Reproducibility](docs/scientific-reproducibility.md),
  [unabhängige Reproduktion](docs/independent-reproduction.md),
  [Regelbewertung und Suchsteuerung](docs/learned-rule-scheduling.md)
- **Entwicklung:** [Architektur](docs/architecture.md),
  [Developer Guide](docs/developer-guide.md), [Testing](docs/testing.md)
- **Erweiterungen:** [Erweiterungssystem](docs/extension-system.md),
  [Plugin-API](docs/plugin-api.md), [Regeldateien](docs/rule-files.md),
  [Java Rewrite Programs](docs/java-rewrite-programs.md),
  [Java Discovery SDK](docs/java-discovery-sdk.md),
  [Optimierungs-SDK](regelsuche-optimization-sdk/README.md),
  [Summen und Iterationen](regelsuche-optimization-sdk/FINITE_SERIES.md),
  [Literaturreferenzen](docs/literature-references.md),
  [Primachsenraum-Signalplugin](docs/periodic-signal-discovery.md),
  [Python-Client](docs/python-client.md)
- **Referenz:** [Dokumentationsindex](docs/README.md),
  [Glossar](docs/glossary.md), [Schema-Katalog](docs/schema-catalog.md),
  lokale Swagger UI unter `/static/openapi/index.html`

## Mitwirken

Offene [GitHub-Issues](https://github.com/carstenartur/Regelsuche/issues) verfolgen eigenständig ausführbare Arbeit. Aufgaben, die Teilnehmende, unabhängige Prüfungen, geschützte Studiendaten oder eine Betriebsfreigabe brauchen, stehen in der [TODO-Liste für externe Beiträge](docs/TODO-extern.md).

Änderungen sollen lokal reproduzierbar bleiben. Der
[Developer Guide](docs/developer-guide.md) enthält den empfohlenen Ablauf; die
[Dokumentationskonventionen](docs/documentation-conventions.md) und die
[Qualitätscheckliste](docs/documentation-quality-checklist.md) gelten für
README, Handbücher, Forschungsseiten und generierte Dokumentation.

## Zitation und Lizenz

Bitte die in [CITATION.cff](CITATION.cff) hinterlegte Version zitieren. Der
archivierte Datensatz ist über DOI
[`10.5281/zenodo.20951900`](https://doi.org/10.5281/zenodo.20951900)
erreichbar.

Für die Silverbox-Ergebnisse bitte den eigenständigen Bericht zitieren:
Carsten Hammer (2026), *Implicit Polynomial Feedback Identification for the
Silverbox Benchmark*, Version 1.0,
[doi:10.5281/zenodo.25021937](https://doi.org/10.5281/zenodo.25021937).

Regelsuche steht unter der [MIT-Lizenz](LICENSE).


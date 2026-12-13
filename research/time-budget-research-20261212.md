# Recherche: zuverlässige Formelentdeckung unter festem Zeitbudget

Stand der Recherche: 12. Dezember 2026. Bezugspunkt ist die integrierte
Forschungsfassung `64850fc511e3b611bb6ffa081d3682f42d327e08`.
Dieser Bericht bewertet Literatur und erkennbare Anschlusslücken. Er behauptet
keine neue Regelsuche-Wettbewerbswertung und verändert keine historischen Läufe.

## Warum Performance jetzt wichtig ist

Der [vollständige eingefrorene ERBench-Nachlauf](https://github.com/carstenartur/Regelsuche/blob/64850fc511e3b611bb6ffa081d3682f42d327e08/docs/research/erbench/native-author-followup-20261212/RESULTS.md)
bilanziert 752 abgeschlossene Fits und 16 Zeitüberschreitungen unter einem
45-Sekunden-Limit einschließlich kaltem JVM-Start. Sieben vorherige strenge
Treffer fehlen wegen dieser Zeitüberschreitungen. Die protokollierte Hostlast
belegt noch keine Ursache für den einzelnen Abbruch.

16/768 entsprechen 2,083 Prozentpunkten maximalem unmittelbar wiedergewinnbarem
numerischem Trefferanteil, selbst unter der starken Annahme, dass sämtliche
abgebrochenen Fits korrekt geworden wären. Die sieben vorherigen Treffer
entsprechen 0,911 Prozentpunkten. Schnellere und rechtzeitig abgeschlossene
Ausführung ist deshalb ein konkreter Qualitätshebel; sie ersetzt die Suche
nach fehlenden Formelstrukturen nicht. Diese 768 Fälle sind nicht die 4.000
Fälle der offiziellen Rangliste.

Eine Suche, die einen gültigen Zwischenstand rechtzeitig liefert, braucht
einen ausdrücklichen Vertrag: Uhrbeginn, Reserve für Validierung und Ausgabe,
vollständige Modellmetadaten und sichtbaren Abbruchgrund. Ein extern getöteter
historischer Versuch bleibt ein Timeout. Seine nachträgliche Umdeutung in einen
Erfolg oder eine Erhöhung des damaligen Limits wäre keine Verbesserung desselben
Versuchs.

## Was die neue Laufzeitdiagnose tatsächlich zeigt

Eine [getrennt vorab festgelegte Trainingsdiagnose](erbench/tail-timeout-diagnosis-20261212/RESULTS.md)
untersucht die lexikographisch erste und letzte der 16 gespeicherten Timeout-IDs
mit dem Deadline-Produktstand `ff7e1a63`. Vier erste Prozesse scheitern nach
abgeschlossener Suche beim Export an fehlenden Harness-Abhängigkeiten; ihre
Fehler und Belege bleiben erhalten. Ein ausdrücklich gesonderter korrigierter
Kontrolllauf verwendet dieselben Eingaben, Optionen und Grenzen nach einem
vollständigen synthetischen Codec-Preflight. Die vier vollständigen Prozesse
brauchen einschließlich JVM-Start, Export und nativer Rückprüfung
2,525–3,077 Sekunden. Innerhalb jedes Falls bleiben die 327 beziehungsweise
437 Kandidaten und ihre Trainingsvorhersage-Fingerprints gleich.

Beide historischen Timeoutbeispiele reproduzieren unter diesen aktuellen,
seriellen Bedingungen keinen Timeout. Die 30-Sekunden-Zulage wird in keinem
Arm erreicht; eine Rettung durch vorzeitigen Suchabbruch ist somit nicht
beobachtet. Externe Holdouts und Wettbewerbsgenauigkeit werden nicht geprüft.
Der andere Produktstand, ein einzelner Prozess und der heutige Hostzustand
erlauben keine Ursachenbehauptung über die damaligen Ausfälle. Der Befund
belegt keine geretteten Wettbewerbshits und ersetzt weder die 16 historischen
Timeouts noch das ursprüngliche `NOT_QUALIFIED`.

## Bereits vorhanden: keine erneute Erfindung bestehender Verfahren

Der [Strategien-Index](https://github.com/carstenartur/Regelsuche/blob/64850fc511e3b611bb6ffa081d3682f42d327e08/docs/research/strategies.md)
und die wissenschaftlichen Kernklassen zeigen bereits:

- variable Projektion bzw. erneute lineare Anpassung bei geänderten inneren
  Koeffizienten, gekoppelte Faktoren und gemeinsame Teilausdrücke;
- robuste Anpassung, getrennte Validierungsgruppen, BIC in ausgewählten
  Teilverfahren und eine sparsame endgültige Modellwahl;
- Intervallprüfungen, adaptive Gegenbeispiele und optionale Extrapolationswahl;
- rekursive Kandidaten, interaktive Provider, dynamische Sparse-Wörterbücher
  und begrenzte Beam-Suche;
- typisierte Formel-/Programmbäume, native Prädiktoren und Exportdiagnose;
- deterministische Begrenzung auf 1.024 Stichprobenzeilen sowie strukturelle
  Duplikaterkennung innerhalb einzelner Provider.

Die bisherige HybridSR-Erweiterung verbessert in einzelnen Vergleichen die
internen Kandidaten, aber nicht die endgültig ausgewählten Formeln.
Zusätzliche Verfahren pauschal zuzuschalten ist deshalb keine belastbare
Strategie zur Verringerung von Zeitüberschreitungen.

## Priorisierte Experimente

### 1. Weniger Arbeit pro tatsächlich geprüftem Kandidaten

**Anschlusslücke:** Wiederverwendung von vorbereiteten Auswertungs- und
Ableitungsplänen sowie kontrollierter Speicherverwaltung dort, wo Profiling
wiederholte Vorbereitung oder Allokation nachweist. Vorhandene native Pläne
sollen die gemeinsame Ausführungsgrundlage bleiben.

Die [Operon-Dokumentation](https://operongp.readthedocs.io/_/downloads/en/latest/pdf/)
beschreibt eine kompakte lineare Baumdarstellung und vektorisierte Auswertung.
Sie zählt die lokale Parameteroptimierung zum gemeinsamen Auswertungsbudget.
Die offiziellen
[SymbolicRegression.jl-Optionen](https://github.com/astroautomata/SymbolicRegression.jl/blob/master/src/Options.jl)
trennen Zeitlimit, Auswertungsbudget, Batching und experimentelle schnellere
Auswerter. Dessen
[Konstantenoptimierung](https://github.com/astroautomata/SymbolicRegression.jl/blob/master/src/ConstantOptimization.jl)
verwendet wiederverwendbare Vorbereitung für Ableitungen.

**Versuch:** Gemessenen Hotspot isolieren; denselben Operatorplan über mehrere
Zeilen mit wiederverwendetem Arbeitsspeicher ausführen. Jede Zeile behält ihre
ursprüngliche Operationsreihenfolge, Guards und elementaren Funktionen.
FMA, Umgruppierung und Näherungen für transzendente Funktionen sind getrennte
Änderungen. Struktur-Caches müssen Parameter, Eingabeschema, Normalisierung und
Auswertungssemantik korrekt unterscheiden.

**Annahmebedingung:** Weniger Wandzeit und Allokation bei unveränderten
Vorhersagebits beziehungsweise ausdrücklich verglichenen NaN-Klassen, und
keine Regression bei kleinen Eingaben. Ein geringerer Arbeitsschrittzähler
allein ist kein Laufzeitnachweis.

### 2. Numerische Kondition der Formel zusätzlich bewerten

**Neue Quelle:** Yu et al., ICML 2026,
[Effective Information Criterion (EIC)](https://proceedings.mlr.press/v306/yu26az.html).
EIC verfolgt die Verstärkung lokaler Rundungsstörungen durch den Rechenbaum.
Für einen Knoten wird die Störverstärkung aus den partiellen relativen
Konditionszahlen seiner Operanden fortgeschrieben. Der Score berücksichtigt
auch instabile innere Teilbäume, die im Endergebnis verborgen sein können.
Das ergänzt Ausdruckslänge, Fitfehler und Endlichkeitsprüfung.

**Anschlusslücke:** Regelsuche prüft bereits Definitionsbereiche und
Extrapolationsgegenbeispiele; ein entsprechender zusammengesetzter
Konditionsscore ist im geprüften wissenschaftlichen Suchpfad nicht vorhanden.

**Versuch:** Zunächst eine begrenzte Diagnose für unterstützte typisierte
Operationen auf Fit-Eingaben. Erst danach als optionale Auswahl unter ähnlich
genauen Kandidaten untersuchen. Nicht unterstützte Guards, echte Nullstellen
und nicht differenzierbare Punkte ergeben einen ausdrücklichen Status statt
eines erfundenen endlichen Scores. Legitimes starkes Wachstum oder echte
Singularitäten dürfen nicht allein wegen ihrer Größe verschwinden.

**Annahmebedingung:** Weniger Extremfehler auf neuen Familien bei erhaltener
Formelwiederfindung und vollständig mitgezählten Diagnosekosten. EIC ist eine
statistische Strukturdiagnose, kein universeller Gleitkommafehlerbeweis.

Die [offizielle Implementierungsdokumentation](https://github.com/tsinghua-fib-lab/EIC/blob/main/README.md)
nennt korrigierte frühe PySR-Vergleiche, darunter einen Unterschied bei der
Kernzahl. Literaturgewinne werden daher nicht als erwartete Regelsuche-Gewinne
übernommen.

**Getrenntes Folgeexperiment:** Die inzwischen ergänzte
[begrenzte optionale Kerndiagnose](conditioning-diagnostic-20261212/README.md)
prüft das unabhängige Baumstörungsmodell, ausdrückliche UNKNOWN-Grenzen und
den zusätzlichen Ausführungsaufwand auf konstruierten Formeln. Sie führt keine
neue Modellwahl ein; die hier vorgeschlagenen Auswahl- und Wettbewerbsversuche
bleiben offen.

### 3. Spezialisierte, begrenzte Normalisierung statt wiederholter allgemeiner Symbolik

**Neue Quelle:** Saegert und Koethe, ICML 2026,
[SimpliPy / Flash-ANSR](https://proceedings.mlr.press/v306/saegert26a.html).
Die Arbeit untersucht die Kosten allgemeiner CAS-Vereinfachung und verwendet
eine spezialisierte regelbasierte Normalisierung. Der berichtete große
Geschwindigkeitsfaktor betrifft ihre Vereinfachungsaufgabe und ist kein
Messwert für Regelsuche.

**Anschlusslücke:** Prüfen, ob über Providergrenzen dieselben bekannten
Strukturen erneut gefittet werden oder teure symbolische Vorbereitungen
wiederkehren. Die vorhandene Duplikaterkennung innerhalb eines Providers
rechtfertigt noch keinen Vorteil durch einen weiteren Cache.

**Versuch:** Unveränderliche Formelskelette und Vorbereitungskosten messen;
einen begrenzten Cache zunächst nur für identische semantische Eingaben
verwenden. Eine algebraische Normalform für wissenschaftliche Hypothesen und
die tatsächliche geordnete Gleitkommaausführung bleiben getrennte Identitäten.
Der externe ERBench-Autorenprüfer bleibt unverändert.

**Annahmebedingung:** Endgültige Modelle und originaler Prüfer liefern dieselben
Ergebnisse; der Gewinn wird einschließlich Hashing, Speicher und Cachemisses
gemessen. Ein neuer Prädiktor mit anderer Operationsreihenfolge braucht einen
eigenen numerischen Vertrag.

### 4. Rechenzeit nach Diagnose und Reife der Kandidaten verteilen

**Quellen:**
[Deliberate Evolution, ICML 2026](https://proceedings.mlr.press/v306/pang26f.html)
trennt Vorschlagserzeugung von Suchsteuerung, struktureller Fehlerdiagnose und
Erfahrungsnutzung. Die Autoren untersuchen dies bei LLM-SRBench; die
Sample-Effizienz überträgt sich nicht automatisch auf CPU-Wandzeit.
[Maturity-Based Replacement, GECCO 2026](https://research.tudelft.nl/en/publications/asynchronous-neuro-evolutionary-symbolic-regression-with-maturity/)
vergleicht neue Strukturen erst mit ähnlich weit angepassten Konkurrenten,
damit aufwendige Parameteranpassung nicht als schlechte Struktur missverstanden
wird.

**Anschlusslücke:** Die integrierten interaktiven Provider teilen Kandidaten und
Restbudgets, zeigen aber noch keinen endgültigen Treffervorteil. Als nächster
Versuch bietet sich eine begrenzte Entscheidung an, welche vorhandenen
Suchfamilien bei einem Datensatz zusätzliche Arbeit erhalten.

**Versuch:** Alle Provider erhalten einen kleinen festgelegten Startanteil.
Nur Fit-Diagnosen wie Residuenstruktur, beobachtete Verbesserung pro Aufwand und
noch nicht abgeschlossene Parameteranpassung steuern zusätzliche Anteile.
Validierungs-/Testziele dürfen keine weiteren Kandidaten auslösen. Varianten
mit weitergereichtem Optimiererzustand müssen explizit reproduzierbar sein.

**Annahmebedingung:** Vergleich gegen die heutigen fairen und interaktiven
Portfolios unter gleicher gesamter Wandzeit, einschließlich Diagnose und
gegebenenfalls Modell-/LLM-Aufrufen. Eine größere Anzahl günstiger Kandidaten
allein genügt nicht.

### 5. Rationale und singuläre Modelle als getrennte Suchfamilie untersuchen

**Quellen:** Zhang et al.,
[rationale Minimaxapproximation und Lawson-Iteration](https://arxiv.org/abs/2308.06991v2),
publiziert in Mathematics of Computation
[DOI 10.1090/mcom/4021](https://doi.org/10.1090/mcom/4021), untersuchen
rationale Approximation über ein konvexes duales Problem mit ausgewiesener
hinreichender Optimalitätsbedingung. Garmaev et al., TMLR 2026,
[Complex Equation Learner](https://infoscience.epfl.ch/entities/publication/af6cfc88-1449-4e11-9f55-cc7c428b5181),
verwenden komplexe Optimierungspfade für schwierige rationale und
bereichsbeschränkte Operatoren.

**Anschlusslücke:** Vorhandene rationale Templates decken keinen allgemeinen
rationalen Approximations-/Initialisierungspfad ab. Ein solcher Pfad könnte
kleine rationale Kandidaten oder bessere Startkoeffizienten liefern.

**Versuch:** Zuerst begrenzte univariate rationale Familien mit bekannten
Polstellen und Negativkontrollen. Die finalen Modelle müssen reell auf ihrem
deklarierten Bereich sein und denselben unabhängigen Prüfer durchlaufen.
Approximation auf beobachteten Punkten ist keine exakte Formelidentität und
kein Beleg für richtige Extrapolation.

**Priorität:** Nach Zeitzuverlässigkeit und Exportkorrektheit. Ein komplexer
neuronaler Optimierer ist kein begründeter Sofortwechsel für das aktuelle
45-Sekunden-Profil.

### 6. Für Silverbox: diskrete Zustandsmodelle und segmentiertes Training

**Zusätzliche Primärquelle:** Die Autorenimplementierung
[Identax](https://github.com/roel-drenth/identax/blob/main/README.md)
verbindet LPV-/NL-LFR-Zustandsmodelle, Daten- und Zustandsskalierung, segmentiertes
Simulationstraining und Adam mit anschließender L-BFGS-Anpassung. Die
[ausführbare Silverbox-Studie](https://github.com/roel-drenth/identax/blob/main/Examples/Silverbox_example.ipynb)
legt Trainings-/Validierungsteilung und eine Initialisierung aus 50 Messwerten
offen; diese 50 Werte je Datensatz werden aus der RMSE ausgeschlossen.
Sie dokumentiert für LPV-LFR mit Multiple Shooting die gerundeten
Test-RMSE 0,222 / 0,289 / 0,240 mV. Das Notebook verwendet 16 CPU-Geräte und
protokolliert 172,4 Sekunden Training. Dies sind Autorenmessungen eines
konkreten Notebooks, keine eigene Reproduktion und kein fairer Laufzeitvergleich
mit Regelsuche. Die arXiv-Primärseite des neuen Identax-Manuskripts war beim
Abruf nicht zugänglich; die Methodenaussagen hier stammen aus Repository
und Notebook.

**Anschlusslücke:** Regelsuche besitzt bereits kontinuierliches
`MultipleShooting`, stabile Filter und die getrennt qualifizierte
polynomiale Feedbacknachoptimierung. Daraus folgt noch kein diskretes
LPV-LFR-Modell mit latenten Zuständen, Encoder und segmentiertem Training.
Ein weiterer Solver mit demselben Namen wäre keine sinnvolle Ergänzung.
Der Ausbau sollte den diskreten Übergang, erlaubte Initialisierungsdaten,
Skalierung, Simulation und Ableitungen als wiederverwendbare Kernverträge
beschreiben; SDK und Wettbewerbsadapter reichen diese nur weiter.

**Versuch:** Zunächst dieselbe begrenzte Modellfamilie mit voller freier
Simulation gegen segmentiertes Training vergleichen. Initialisierung,
Trainings-/Validierungsauswahl und alle Rechenkosten werden vorab festgelegt.
Neue latente Modellfamilien folgen als eigener Arm. Testdaten beeinflussen
weder Struktur noch Parameter oder Abbruchregel. Der
[vorhandene Teilnehmervergleich](participant-methods-20261212/README.md)
bleibt die Grundlage für NL-LFR, SUBNET und stabile Residualblöcke.

**Einordnung:** Die Regelsuche-v2-Werte 0,225626 / 0,290589 / 0,239058 mV
liegen nahe bei diesem veröffentlichten Notebook-Beispiel. Die verwendeten
Strukturvorkenntnisse, interne Datenteilung und Hardware unterscheiden sich.
Daraus wird weder ein gemeinsamer Rang noch eine allgemeine Überlegenheit
abgeleitet. Neue veröffentlichte Methoden können der kuratierten Ergebnisliste
voraus sein; deshalb sind beide Quellen zu prüfen.

Zwei weitere neue Quellen haben einen anderen Schwerpunkt:
[Bayesian Tree-Adjoining Grammars](https://arxiv.org/abs/2609.31368)
untersuchen gemeinsame Unsicherheit von Struktur und Parametern für dynamische
Modelle. Das ist ein längerfristiger Kandidat für strukturierte Vorschläge,
kein belegter schneller Ersatz für den aktuellen Fit. Die
[Studie zur Bibliotheksgestaltung](https://arxiv.org/abs/2612.11976)
trennt geringe Residuen von korrekter Struktur- und Koeffizientenrekonstruktion.
Sie stützt die Notwendigkeit, Kandidatenabdeckung und numerische Kondition
gesondert zu messen. Beide wurden über ihre arXiv-Metadaten/Abstracts gesichtet;
eine vollständige Implementierungsbewertung steht aus.

## Wo weitere Recherche den größten Nutzen hat

| Quelle | Gesuchte Erkenntnis | Aktuell belegter Einstieg |
| --- | --- | --- |
| PMLR: ICML, AISTATS, UAI; OpenReview: ICLR, TMLR | Formelrepräsentation, Kondition, Suchsteuerung, Vortraining | EIC, SimpliPy, Deliberate Evolution, Complex Equation Learner |
| ACM GECCO / SIGEVO | Lokale Anpassung, Auswahl, Budgetvergabe, Diversität | [GECCO-2026-Programm](https://gecco-2026.sigevo.org/Accepted%2BPapers) |
| Offizielle PySR-, Operon-, UDFS- und DSO-Repositories | Ausführbare Architektur, Budgets, Korrekturen und Reproduktion | [PySR](https://github.com/astroautomata/PySR), [Operon](https://github.com/heal-research/operon), [UDFS](https://github.com/kahlmeyer94/DAG_search), [DSO](https://github.com/dso-org/deep-symbolic-optimization) |
| AMS Mathematics of Computation, SIAM-Numerik, numerische Primärarbeiten auf arXiv | Stabile lineare Algebra, rationale Approximation, Fehlergrenzen, Interpolation | Lawson/Minimax-Arbeit; direkte AMS-Recent-Seite war beim Abruf nicht zugänglich |
| Veranstalter-Repositories und deren Auswerter | Tatsächliche Syntax, Prozesslimits und Bewertungsfehler | ERBench, SRBench/SRBF, nonlinearbenchmark.org |
| IFAC, IEEE Control Systems Letters, Automatica und Autoren-Repositories zur Systemidentifikation | Initialisierung, latente Zustände, freie Simulation, segmentiertes Training und Stabilität | Identax, NL-LFR, SUBNET; vorhandene Regelsuche-Bausteine vor einem Neubau abgleichen |
| OpenAI/math samt Versionshistorie | Wiederverwendbare konkrete mathematische Verfahren und formal prüfbare Aussagen | [History vom 12.12.2026](https://github.com/openai/math/blob/main/history.md) |

Die neue OpenAI/math-Veröffentlichung vom 12. Dezember betrifft unter anderem
Transzendenz, diophantische Probleme und Zetafunktionen. Aus dem geprüften
Katalog ergibt sich kein unmittelbar einsetzbarer Ersatz für die jetzige
ERBench-Laufzeitsteuerung. Das Repository beschreibt seine Manuskripte selbst
als Forschungsdaten unterschiedlichen Prüfstands. Ein Einbau braucht einen
konkreten ausführbaren Mechanismus und einen unabhängigen Vergleich; ein
weitreichender theoretischer Satz allein ist keine praktische Beschleunigung.

Zwei weitere bestätigte GECCO-Arbeiten sind als Ergänzung interessant:
[Modellauswahlvergleich](https://arxiv.org/abs/2605.11233) für MDL/BIC und
[Diversified Residual Symbolic Regression](https://arxiv.org/abs/2605.15809)
für unterschiedliche Residuenmuster. Erstere findet keinen überall dominanten
Maßstab; letztere liefert mehrere plausible Beziehungen. Das passt eher zu
rauschbehafteten bzw. gemischten Daten als zu einer pauschalen Verbesserung der
exakten ERBench-Recovery.

## Vergleichsprotokoll für eine belastbare Entscheidung

1. Einen neuen Protokollstand, Quell-Commit, Laufzeit, Datengenerator,
   Familienaufteilung, Seeds, Kernzahl, Speicherlimit und Gesamtzeitbudget vor
   dem ersten Messlauf festhalten. Historische Ergebnisse bleiben unverändert.
2. Trainingsfamilien und frische Bestätigungsfamilien trennen. Testantworten
   werden erst geöffnet, wenn Modelle und sämtliche Auswahlentscheidungen
   eingefroren sind. Gelernte Zustände und Archive stammen ausschließlich aus
   den erlaubten Trainingsquellen.
3. Kalten Prozessstart, Einlesen, Vorbereiten, Suche, interne Validierung und
   Export getrennt messen; die primäre Gesamtzeit enthält alle vom Protokoll
   berechneten Phasen. Warme Laufzeiten sind zusätzliche Diagnosen.
4. Bei beiden Verfahren dieselben CPU-/Speicherressourcen verwenden und
   konkurrierende schwere Builds während der Messung vermeiden. PySRs
   Standardparallelität darf nicht unbemerkt eine andere Kernzahl nutzen.
5. Für jeden begonnenen Fall fristgerechte gültige Ausgabe, Abbruchgrund,
   numerische Fehler, exakte/Autoren-Recovery, Extremfehler, p95/p99 und
   Komplexität berichten. Fehlende und nicht endliche Ergebnisse bleiben im
   Nenner. Auswahl- und Transportübereinstimmung sind getrennte Messgrößen.
6. Jede Änderung einzeln und anschließend ihre Kombination prüfen. Vorrang
   haben mehr korrekt abgeschlossene Fälle bei gleichem Gesamtbudget sowie
   weniger Extremfehler ohne Verlust korrekter Gesetze. Eine bessere
   Teilkennzahl autorisiert keine neue Spitzenplatzbehauptung.

Die vorgeschlagenen Quellen liefern prüfbare Hypothesen. Welcher Ansatz einen
Spitzenplatz ermöglicht, entscheidet erst ein neuer fairer Vergleich mit dem
unveränderten Veranstalter-Auswerter und anschließend die offizielle Wertung.

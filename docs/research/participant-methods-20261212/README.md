# Teilnehmermethoden: übertragbare Ideen und begrenzte Feedback-Nachoptimierung

Stand: 12. Dezember 2026. **Entwicklungsbefund, keine neue Wettbewerbswertung.**

## Quellen und Entscheidung

Die [Ergebnisplattform](https://www.nonlinearbenchmark.org/results-reporting)
fordert freie Simulation, die offiziellen Train-/Validierungs-/Testaufteilungen,
einen Methodenbericht und öffentlichen Code. Historische Einträge mit anderen
Aufteilungen sind gesondert markiert. Die
[eingebettete Gesamttabelle](https://docs.google.com/spreadsheets/d/11qXEYX8NhD5URPkoXOv8x_8qXkcHzSuMJBs3Zf8pppQ/htmlembed/sheet?headers=false&gid=0)
enthielt beim Abruf 134 Einträge zu neun Systemen. Ihre Zahlen dürfen nicht über
unterschiedliche Systeme, Initialisierungen, Vorkenntnisse oder Trainingskosten
hinweg als gemeinsame Rangliste gelesen werden.

Die folgenden Prioritäten sind unsere Einschätzung anhand der Primärquellen und
des vorhandenen Codes. Sie behaupten keine Gewinne durch noch nicht implementierte
Architekturen.

| Priorität | Teilnehmeransatz | Übertragbarer Mechanismus | Regelsuche: vorhandener Baustein und verbleibende Arbeit |
| --- | --- | --- | --- |
| 1 | Floren, Noël, Swevers: NL-LFR | Gute lineare/blockweise Initialisierung, danach Minimierung des vollständigen Simulationsfehlers | `PolynomialFeedback.fit` liefert einen QR-Start. Neu ist die unten geprüfte optionale Simulationserror-Nachoptimierung. BLA/latente NL-LFR-Initialisierung bleibt offen. |
| 2 | Beintema, Tóth, Schoukens: SUBNET | Kürzere Simulationssegmente und aus der Vergangenheit geschätzte Anfangszustände erleichtern das Training | `MultipleShooting` existiert für kontinuierliche RK4-Systeme. Ein diskreter Zustandsencoder mit getrennter Qualifikation fehlt; der bestehende Baustein ist kein vollständiges SUBNET. |
| 2 | Györök et al.: stabile LFR-Erweiterung | Physikalisches Modell plus gelernte Korrektur; Wohlgestelltheit und bei gewählter Variante Kontraktion der gesamten Struktur | Der implizite kubische Feedbackschritt hat eine monotone algebraische Lösung. Das ist keine globale dynamische Stabilitätsgarantie. Stabile Residualblöcke sind ein gesonderter Ausbau. |
| 3 | Forgione/Piga: dynoNet | Differenzierbare lineare IIR-Blöcke mit statischen Nichtlinearitäten; stabile Parametrisierung geeigneter Filter | Wiederverwendbare dynamische Blöcke mit symbolisch gefundenen Nichtlinearitäten sind aussichtsreich für Wiener–Hammerstein. Sie fehlen als kombinierbare Suchfamilie. |
| 3 | Dehkordi et al.: normalisierte Gray-Box-Zustandsmodelle | Normalisierung auch der verborgenen Zustände während des Trainings | Zielskalierung ist teilweise vorhanden. Latente Zustände und Optimiererkoordinaten brauchen eigene, maßstabstreue Verträge; keine pauschale Behauptung, Normalisierung sei bereits vollständig. |
| 4 | Saiapin/Batselier: TNKM | Niedrigrangige Tensorprodukte von Polynomen, Fourier- oder Splinebasen bilden Interaktionen ab | Die vorhandenen additiven Knicke erfassen keine allgemeinen Produktinteraktionen. Ein begrenzter CP-/TT-Provider wäre ein neuer Forschungsauftrag mit Rang- und Arbeitsbudget. |
| Später | Rufolo et al.: In-context-Transformer | Vortrainiertes Dynamikmodell als Vorschlagsgeber oder Datenregularisierung | Ein kompletter Port ist derzeit nicht die erste Priorität. Inferenzzeit und umfangreiches Vortraining müssen getrennt gerechnet werden. |

Primärquellen:

- [Floren et al., Paper](https://arxiv.org/abs/2503.14409),
  [Autorenimplementierung](https://github.com/merijnfloren/freq-statespace).
  Die Initialisierung nutzt periodische Daten und latente Signale, gefolgt von
  nichtlinearer Optimierung; bei wiederholten Perioden ist eine frequenzabhängige
  Rauschgewichtung möglich. Diese Voraussetzungen gelten nicht für jede Messreihe.
- [Beintema et al., Paper](https://arxiv.org/abs/2012.07697),
  [Autorenimplementierung](https://github.com/GerbenBeintema/SS-encoder-WH-Silver).
  Der Encoder erzeugt Anfangszustände aus einer Eingangs-/Ausgangshistorie; Training
  über Teilsequenzen und freie Evaluation bleiben unterschiedliche Aufgaben.
- [Györök et al., Paper](https://arxiv.org/abs/2604.11421),
  [Autorenimplementierung](https://github.com/AIMotionLab-SZTAKI/StableLFRaugmentation).
  Wohlgestelltheit und Kontraktion werden durch Parametrisierung abgesichert.
  Die stärkere Stabilitätsbedingung kann Modellflexibilität und Genauigkeit kosten.
- [dynoNet, Paper](https://arxiv.org/abs/2006.02250),
  [Autorenimplementierung](https://github.com/forgi86/dynonet).
- [Normalisierung, Paper](https://doi.org/10.1016/j.automatica.2025.112659),
  [Autorenimplementierung](https://github.com/MiladBnit/GreyBox-Neural-State-Space-Normalization).
- [TNKM, Autorenimplementierung und Paperverweis](https://github.com/AlbMLpy/tnkm).
- [In-context-Systemidentifikation, Autorenimplementierung](https://github.com/PuraFilippo/sysid_benchmarks).

Diese dynamischen Methoden adressieren nur einen Teil der Regelsuche-Aufgaben.
Sie beheben nicht automatisch extreme Extrapolationsfehler statischer Formeln,
fehlende Kandidaten, Skalierungsfehler oder Abweichungen zwischen nativer und
exportierter Auswertung. Dafür werden die eigenen, getrennten Diagnosen benötigt.

## Umgesetzter mathematischer Kern

`PolynomialFeedbackRefinement` übernimmt ein vorhandenes Feedbackmodell, seine
Anpassungsdaten, eine feste gemessene Initialisierung und explizite Grenzen.
Nach der Initialisierung stammen alle rückgekoppelten Ausgänge aus der eigenen
Simulation. Spätere Messwerte bilden ausschließlich die Residuen.

Die Nachoptimierung verwendet analytisch rekursive Sensitivitäten und das
vorhandene QR-Verfahren mit spaltenrelativer Dämpfung. Eine implizite kubische
Konstante bleibt durch Projektion nichtnegativ. Jeder vorgeschlagene Schritt
muss die tatsächlich frei simulierte Anpassungszielfunktion strikt verbessern.
Nichtendliche oder sonst ungültige Versuche dürfen den besten endlichen Kandidaten
nicht ersetzen. Bei Budgetende bleibt die beste bereits akzeptierte Lösung
erhalten; ohne akzeptierte Verbesserung bleibt der ursprüngliche Start erhalten.

Begrenzt sind Iterationen, Simulationsversuche, Messwerte, Jacobimatrixspeicher
und gezählte Arbeit. Die Arbeit zählt vorher reservierte simulierte Ausgabewerte
und skalare Sensitivitätseinträge, auch für verworfene Versuche. QR-Rechenoperationen
sind nicht darin enthalten; ihre Dimensionen sind begrenzt und ihre Zeit geht in
die Wandzeit ein. Unterbrechungen bleiben erhalten. Während eines bestehenden
QR-Aufrufs erfolgt die Weitergabe erst nach dessen Ende; eine sofortige Abbruchlatenz
wird nicht zugesagt.

Dies ist eine optionale lokale Parameteranpassung. Sie erweitert weder die
Struktursuche noch garantiert sie globale Konvergenz, dynamische Stabilität oder
einen Vorteil auf unbekannten Systemen. Bestehende Silverbox-Auswahl und Standards
werden dadurch nicht automatisch geändert.

## Vorab festgelegter Entwicklungsvergleich

Das [Protokoll](PROTOCOL.md) wurde zusammen mit dem ausführbaren Versuch in
Commit `6c5d129` vor dem ersten Panel-Lauf festgeschrieben. Es umfasst drei bekannte
Strukturen, vier Seeds und zwei Rauschstärken: 24 gepaarte Fälle. Anpassung,
Validierung und externe Bewertung verwenden unabhängige Eingaben und Rauschziehungen.
Beide Arme erhalten dieselbe bekannte Struktur. Die zusätzliche Auswahl verwendet
ausschließlich den Fehler auf den Validierungsdaten; die externen Daten sind
niemals Auswahl- oder Abbruchkriterium. Offizielle Silverbox-Testdaten werden nicht
gelesen.

| Externe Bewertung, 24 Fälle | Rohe Nachoptimierung: besser / schlechter / gleich | Auswahl über Validierung: besser / schlechter / gleich |
| --- | ---: | ---: |
| Gegen die rauschfreie erzeugende Kurve | 22 / 2 / 0 | 21 / 0 / 3 |
| Gegen neue verrauschte Beobachtungen | 21 / 3 / 0 | 21 / 0 / 3 |

Der Median des Verhältnisses neuer zu alter RMSE beträgt gegen die rauschfreie
Kurve 0,5311 und gegen neue verrauschte Beobachtungen 0,9832. Diese beiden Aussagen
messen Verschiedenes: Reduktion des Modellfehlers und Fehler einschließlich
unvermeidbaren neuen Messrauschens. Sämtliche 24 Anpassungszielfunktionen werden
kleiner. Die Validierung wählt 21 Nachoptimierungen. Die zwei beziehungsweise drei
Verluste des ungefilterten Arms bleiben ausdrücklich in den Rohdaten enthalten.

Der erste Lauf benötigte in diesem einzelnen Entwicklungsprozess insgesamt
0,0105 Sekunden für die Ausgangsfits und zusätzlich 0,0798 Sekunden für die
Nachoptimierungen. Das ist kein Hardwarevergleich oder belastbarer Laufzeitbenchmark.

- [Unveränderte ursprüngliche Messdaten](feedback-panel-original.tsv),
  Quellstand `6c5d129`, SHA-256
  `aa7d46f2a7009d85e63a57628035dcd46aea6317a65612daf69b7a111cb72e95`.
- [Getrennte Wiederholung nach Reviewkorrekturen](feedback-panel-reviewed.tsv),
  Quellstand `9feacf4`, SHA-256
  `76e62245b2441c6b66a6e4356649c5aec8fc909a76998d693b576b2e41d880ce`.
  Die Ergebniszählungen und Medianverhältnisse bleiben gleich. Die Wiederholung
  dient der Regressionskontrolle auf bereits bekannten Daten, nicht als neue
  unabhängige Bestätigung.

Die genannten Git-Kennungen bezeichnen die lokalen eingefrorenen Quellstände;
die thematischen Veröffentlichungscommits können eine andere Historie besitzen.
Das [Quellmanifest](source-manifest.json) bindet Implementierung, Kontrolltests,
Versuch und Protokoll zusätzlich durch SHA-256. Um den ursprünglichen Stand aus
dem geprüften Stand wiederherzustellen, lässt sich in einem getrennten Checkout
der [exakte Reviewkorrektur-Patch](review-corrections.patch) mit `git apply -R`
zurücknehmen. Das verändert nur die beiden dort aufgeführten Quelldateien.

Lokale Reproduktion mit Java 25 und Maven aus dem Projektstamm:

```bash
mvn -B -ntp -P\!product-reactor -pl regelsuche-math-algorithms -am \
  -Dtest=PolynomialFeedbackRefinementTest,PolynomialFeedbackRefinementStudyTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -DfeedbackRefinementReport=/absoluter/neuer/pfad/feedback.tsv test
```

## Fehlergeschichte und unabhängige Kontrolle

Die anfängliche Sensitivitätskontrolle fand einen echten Fehler: Direkte Beiträge
späterer Ausgangslags überschrieben schon angesammelte rekursive Beiträge. Nach
Umstellung auf Addition stimmen die analytischen Ableitungen mit unabhängigen
zentralen Differenzen überein. Dieser Fehler wurde vor dem ersten Panel behoben.

Das anschließende unabhängige Review reproduzierte zwei weitere Randfälle:

1. Ein Start am kubischen Randwert null verwarf alle Schritte mit negativer
   unbeschränkter Kubikrichtung, auch wenn andere Koeffizienten sich verbessern
   konnten. Die neue Kandidatenprojektion behebt dies.
2. Ein sehr großer, längst nicht mehr rückgekoppelter Initialisierungswert änderte
   die Normierung und stoppte die Anpassung vorzeitig. Die Normierung verwendet
   jetzt ausschließlich den bewerteten Verlauf nach der Initialisierung.

Die beiden neuen Regressionen scheiterten vor den Korrekturen und bestehen danach.
Eine dritte Kontrolle schützt die bereits akzeptierte Verbesserung bei
Budgetende. Insgesamt bestehen zehn mathematische Kontrollen; der explizite
Panel-Test ist im normalen Testlauf deaktiviert. Die ursprünglichen Paneldaten
wurden nicht überschrieben und keine Schwellen anhand externer Fälle nachgestellt.

## Konsequenz für die Wettbewerbe

Die Beobachtung rechtfertigt den optionalen wiederverwendbaren Kern und eine
weitere, eigenständige Qualifikation auf realen Trainings-/Validierungsdaten.
Sie rechtfertigt noch keine neue Silverbox-Einreichung. Dafür muss zunächst eine
auf Trainings-/Validierungsdaten eingefrorene Modell- und Ressourcenentscheidung
auf der offiziellen Aufteilung reproduziert werden. Der vorhandene Bericht
müsste die neue Methode, Kosten und sämtliche drei offiziellen Fehlerwerte
abbilden. Die übrigen genannten Architekturen bleiben ausdrücklich offene
Forschungsarbeiten.

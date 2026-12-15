# SDK und Anschluss der numerischen Suche

## Befund und Entscheidung

Die wiederverwendbaren Verfahren liegen bereits in Math Algorithms;
Discovery verbindet Suchläufe, Evidenz, Archive und Messplanung. Das Discovery-SDK
delegiert an diese Schichten. Diese Abhängigkeitsrichtung bleibt bestehen.
Der Auftrag erlaubt ausdrücklich API-Änderungen ohne Rückwärtskompatibilität.
Die bisher allein dafür vorhandenen parallelen Options-, Ergebnis- und
Transporttypen werden deshalb vereinheitlicht. Ein willkürlicher Umbau
anderer, unabhängiger mathematischer Fähigkeiten ist dafür nicht nötig.

Bei der Prüfung des integrierten Stands `cab9955` waren die typisierten
Provider-Portfolios über Java-Einzelsuche, Kreuzvalidierung und den
Wettbewerbsadapter ausführbar. Drei vorhandene Verbraucher verwendeten
hingegen noch ausschließlich `EquationProviderConfiguration` aus v1:
aktive Messplanung, `domains experiment` und `domains monitor`.
Die gemeinsame `ConfiguredEquationSearch.Session` konnte v2 bereits ausführen.

Die Korrektur verbindet diese Verbraucher mit `EquationProviderPlan` und
verwendet denselben Suchdienst. `EquationSearchConfiguration` bündelt
Suchoptionen und Providerplan als einen unveränderlichen Wert für
Einzelsuche, Kreuzvalidierung und aktive Messplanung. Eine Session bindet
diese Konfiguration beim Erzeugen; spätere Fits können nicht versehentlich
unter einem anderen Profil ihr Restbudget verbrauchen.

## Gemeinsame fachliche Typen statt SDK-Kopien

`EquationSearchOptions`, `EquationProviderPlan` und die mathematischen
Ergebnisobjekte besitzen bereits getrennte, typisierte Aufgaben. Die
direkte Rückgabe eines Kerntyps über das SDK ist keine Rückabhängigkeit:
Das SDK hängt vom Kern ab, innere Module benötigen das SDK nicht.
Neue SDK-Kopien sämtlicher Optionen und Ergebnisse würden zwei parallele
Verträge und Übersetzungen erzeugen. Das wäre erst bei einer konkreten
unabhängigen Versionierungs- oder Transportanforderung zu rechtfertigen.

Die frühere SDK-Klasse `ActiveEquationExperiments` kopierte Angebote,
Optionen, Runden und Ergebnisse aus Discovery und benötigte einen Adapter
zur Erhaltung der Angebotsidentität. Sie entfällt. Zwei Methoden der
zentralen Fassade `RegelsucheDiscovery` verwenden die fachlichen
Discovery-Typen direkt. Die aktive `Options` enthält dieselbe
`EquationSearchConfiguration`; das einzige aktive `Result` hält immer
auch die Suchhistorie. Die configured/unconfigured-Doppelung entfällt.

Ebenso gibt es einen `ScientificSearchReportCodec.Snapshot` und einen
`decode`-Einstieg für beide gespeicherten Berichtsversionen. API-Vereinheitlichung
ändert keine gespeicherten RSQ1-/RSQ2-Bytes und keine historischen
Versuchsdaten. Aktuelle Java-Verbraucher müssen die neuen Signaturen
verwenden. Historische quellengebundene Versuche bleiben an ihrem damaligen
Commit reproduzierbar.

## Verträge für Konfiguration und Arbeit

Vorher wurden Suchoptionen und Providerplan getrennt übergeben:

```java
// Frühere numerische API.
RegelsucheDiscovery.discoverConfiguredEquations(x, y, searchOptions, providers);
```

Revision 2 verwendet einen wiederverwendbaren Wert und denselben Ergebnisvertrag:

```java
var configuration = new EquationSearchConfiguration(searchOptions, providers);
var run = RegelsucheDiscovery.discoverConfiguredEquations(x, y, configuration);
```

Aktive Verbraucher importieren `de.regelsuche.discovery.scientific.ActiveEquationExperiments`
für die fachlichen Typen und rufen die zentrale SDK-Fassade auf. Das frühere
`ConfiguredResult.result().equations()` wird zu `Result.equations()`;
`searchHistory()` steht immer direkt am Ergebnis zur Verfügung.

| Aufruf | Provider-Ausführung | Grenze der gemeinsamen optionalen Arbeit |
|---|---|---|
| Einzelsuche | Eine neue Session | Ein Suchlauf |
| Konfigurierte Kreuzvalidierung | Frische Session für jeden Fold und den abschließenden Fit | Pro Suchlauf; sechs Folds plus abschließender Suchlauf |
| Aktive Messplanung | Eine Session für die erste Suche und alle nachfolgenden Fits | Kumulativ über die ganze Messreihe |
| Streamingmonitor | Eine Suche auf der separaten Trainingsdatei | Ein Suchlauf; spätere Messungen lösen keinen Fit aus |

Die kumulative Rechnung betrifft die bereits instrumentierten
Generierungsoperationen, Fit-Knotenauswertungen und Kandidatenplätze. Die
unterschiedlichen lokalen Vorverarbeitungsgrenzen der Provider gelten je
Aufruf und werden nicht als gleichartige Operationen zusammengerechnet.
Bezahlte Beobachtungen besitzen ein eigenes Kostenbudget. Diese Größen sind
keine garantierte Wandzeit oder vollständige FLOP-Zählung.

Die Namen und die kanonische v1-/v2-Konfiguration sind an allen drei
Verbrauchern dieselben. Historische v1-Textausgaben und RSQ1-Berichte bleiben
erhalten. Portfolios nutzen eindeutige indizierte Textschlüssel und den
vorhandenen RSQ2-Bericht. Aktive Läufe halten ihre vollständige unveränderliche
Suchhistorie einschließlich abnehmender Restbudgets fest.

```java
var providers = EquationProviderPlan.named("projected-response,additive-knots");
var configuration = new EquationSearchConfiguration(EquationSearchOptions.standard(), providers);
var options = new ActiveEquationExperiments.Options(
        configuration, .05, 8, 2,
        ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST, 17);
var run = RegelsucheDiscovery.runEquationExperiment(
        inputs, targets, offers, observationBudget, options, observe);
```

```text
domains experiment TRAIN.csv MENU.csv 10 17 --provider projected-response,additive-knots
domains monitor TRAIN.csv --provider additive-knots --png trace.png < STREAM.csv
```

Mit `--provider-config` kann stattdessen die vollständige kanonische
Konfiguration mit allen lokalen und gemeinsamen Grenzen übergeben werden.
Skalare Provider bleiben für gruppierte Messreihen gesperrt, soweit ihr
bestehender Vertrag das verlangt. Der Monitor zeigt diese Ablehnung an;
er wechselt nicht unbemerkt auf eine andere Strategie.

## Ergebnisobjekte und Grenzen

`EquationSearchRun` verbindet Rangliste und Evidenz eines einzelnen Aufrufs.
Die aktive `Result` hält das zuletzt ausgewählte Modell und die vollständige
Suchhistorie. `ConfiguredEquationValidation.Run` hält die einzelnen
Aufrufe und den vollständigen finalen Modellpool. Symbolischer Rang,
Referenzmodell und Poolposition sind verschiedene Informationen und werden
nicht auf einen gemeinsamen Rang reduziert.

Der bisherige algebraische Ausdruck, eine wiederverwendbare Suchformel und
der tatsächliche native Prädiktor besitzen verschiedene Verträge. Native
Ausführungsbeschreibungen dürfen deshalb nicht durch den Anschluss an SDK,
Transport oder Diagnose automatisch zu Suchkeimen oder Gesetzesarchiven
werden. Ein Callback ohne vollständige Beschreibung bleibt ausdrücklich
opaque. Eine Darstellungslücke ist keine Berechtigung, aus dem angezeigten
Ausdruck einen vermeintlich gleichwertigen Prädiktor zu rekonstruieren.

## Native Prädiktoren im SDK

`PreparedEquation.sourceNativeProgram()` stellt die vollständige begrenzte
Beschreibung des ursprünglichen Prädiktors bereit, wenn sie vorhanden ist.
`traceSource(row, maximumEvents)` führt genau diese Quelle diagnostisch aus.
Die normale Vorhersage und ein gegebenenfalls ausgewählter gemeinsamer
Registerplan bleiben unverändert. Die Traces beschreiben die Quelle und
zählen nicht die eingesparten Operationen eines solchen Registerplans.
Ein nativer Prädiktor ohne algebraische Suchformel wird als `NATIVE_PROGRAM`
angezeigt; nicht beschreibbare Callbacks bleiben `ORIGINAL_EVALUATOR`.

```java
var prepared = RegelsucheDiscovery.prepareEquation(model);
var source = prepared.sourceNativeProgram();
if (source.isPresent()) {
    byte[] data = RegelsucheDiscovery.encodeNativeProgram(source.orElseThrow(), columns);
    var imported = RegelsucheDiscovery.decodeNativeProgram(data);
    double prediction = imported.program().applyAsDouble(row);
    var trace = imported.program().trace(row, 256);
}
```

Encoder und Decoder delegieren an den vorhandenen `ScientificNativeProgramCodec`.
Grenzen, kanonisches RNP1-Format, Reihenfolge der Fließkommaoperationen und
Laufzeitbedingungen bleiben dessen Vertrag. Bei unbekannten oder zu großen
Beschreibungen bleibt das optionale Programm leer und der ursprüngliche
Prädiktor ausführbar. Ein fehlendes Programm wird nicht aus dem angezeigten
Ausdruck rekonstruiert. Diese Metadaten erzeugen weder neue Suchkeime noch
neue Einträge in algebraischen Gesetzesarchiven.

## Weitere Anschlüsse und ihre Qualifikation

| Baustein | Umgesetzter Anschluss | Nachweis und Grenze |
|---|---|---|
| Feedback-Verfeinerung | `PolynomialFeedbackSelection` im Mathematikkern, dünner SDK-Aufruf `discoverRefinedFeedbackLaw` | Validierung wählt vor dem Vollfit; eingefrorene Silverbox-Auswertung verbessert alle drei offiziellen Segmente. Der [finale v2-Bericht](../research/silverbox/technical-report-v2.md) gehört zur [Einreichung vom 12. Dezember 2026](../research/silverbox/submission-v2-receipt-20261212.md); die Kuratorenannahme steht aus. |
| Merkmalsinteraktionen | `KnotInteractionCandidates`, typisierter `KnotInteractions`-Provider und gemeinsamer Suchdienst | 18 auf 24/48 Fälle bei gleichem gesamten Vorverarbeitungslimit, zusätzlichen Fitkosten und zwei Verlusten. Optionaler Anbieter. |
| Diskreter Anfangszustand | `StableSecondOrderDynamics.initialize` mit ausschließlich vergangenen Eingaben und Ausgaben | Zwei Zustände per QR, kein gelernter SUBNET-Encoder. Die Initialisierung verbessert nicht jeden Fall. |
| Stabile dynamische Blöcke | Mathematischer Zweipolfilter und `fitStableInputDynamics` als SDK-Einstieg | Symbolische Eingangsfunktion, eigene Zustands-, Fit- und Prognoseobjekte. Neue Eingangsfamilien profitieren, implizites kubisches Feedback bleibt beim bisherigen Modell besser. |
| Fehlerbewertung über große Zahlenbereiche | Gemeinsames `numeric.RootMeanSquareError` für Feedbackwahl und Dynamik | Große und kleine endliche Restfehler bleiben bewertbar; unabhängig geprüfte Endlichkeitsgrenze. Kein allgemeiner Anspruch auf korrekt gerundete RMSE. |

Die [Feedback-Qualifikation](../research/silverbox/refinement-20261212/README.md),
der [Interaktionsvergleich](../research/knot-interactions-20261212/README.md),
der [Dynamikvergleich](../research/stable-dynamics-20261212/README.md) und die
[Numerikprüfung](../research/feedback-metrics-20261212/README.md) behalten eigene
Datenteilungen, Gegenbeispiele und Arbeitsgrenzen.

Der dynamische Fit erhält vorgegebene reine `ScientificFormula`-Eingangsfunktionen.
Er erweitert damit die Wiederverwendung des bestehenden Formelkerns.

Die vorhandene kontinuierliche Multiple-Shooting-Schnittstelle ersetzt
keinen diskreten Zustandsencoder. Ein diskretes Zustandsmodell nur als
gewöhnlichen Tabellen-Provider anzubieten würde Zeitabhängigkeiten und
Anfangszustände verdecken. Eine deklarierte Begrenzung statischer Werte ist
ebenso wenig ein Stabilitätsbeweis für ein dynamisches System. Die jeweiligen mathematischen Verträge sind in den verlinkten Entwicklungsstudien
qualifiziert; daraus folgt keine globale Wettbewerbsüberlegenheit.

Der [konkrete Zweipolanschluss](../research/stable-dynamics-20261212/README.md)
setzt inzwischen genau diesen zeitlichen Vertrag um. `fitStableInputDynamics`
akzeptiert Fitwerte und eine gemeinsame begrenzte Konfiguration; das Ergebnis
enthält Modell, ersten und besten Fit sowie gemessene Arbeit. Ein typisierter
Filterzustand verbindet die getrennten Aufrufe für Vergangenheit und Zukunft.
Vorhandene `ScientificFormula`-Bäume werden wiederverwendet, ohne eine zweite
SDK-Sprache oder eine allgemeine ungenutzte Zustandsraumschnittstelle zu schaffen.
Die Pole betreffen den linearen Block; Ausdrucksdomänen und nichtlineare
Rückkopplung bleiben eigenständige Bedingungen. Die Gegenprobe mit implizitem
Feedback verhindert, aus diesem begrenzten Befund einen Ersatz der bisherigen
Dynamikfamilie abzuleiten.

## Prüfung

Die gezielten Tests prüfen die Erreichbarkeit von v2-Providern in aktiven
Aufrufen und beiden CLI-Pfaden, fortlaufende Budgetbelastung über mehrere
Fits, unveränderte Identität bezahlter Angebote, Bestätigung ohne Nachfit,
kanonischen RSQ1-/RSQ2-Replay und unveränderte mathematische Auswahl. Der Monitor wird
mit gleichen Trainingswerten und absichtlich verschiedenen späteren
Zielwerten ausgeführt; die gefittete Formel bleibt gleich. Diese Prüfung
belegt Integration und Informationsgrenzen, keinen zusätzlichen
Wettbewerbsscore.

Die getrennte native SDK-Prüfung umfasst neun SDK- und zwei Codec-Tests.
Importierte Prädiktoren und Quelltraces behalten auf den konstruierten
Kontrollen die Vorhersagebits einschließlich signierter Nullwerte,
Unter-/Überlauf und abgelehnter Laufzeitbedingungen. Unbekannte Callbacks
und zu tiefe Formeln bleiben ausführbar, ohne eine Beschreibung zu erfinden.
Ein erster Testlauf verwendete irrtümlich den Enum-Namen `SIN` statt des
kanonischen Trace-Operationsnamens `sin`; nach Korrektur der Kontrolle
bestehen alle elf Tests. Produktions- und Testquellen werden mit
`-Xlint:all -Werror` kompiliert.

# Begrenzter Transport von Rechenplänen und Auswertungsspuren

## Vertrag

`JointComputationPlan.searchExpression(charge)` verwendet den vorhandenen
DAG-Resolver und belastet denselben Callback vor dem Aufbau der Ausgabehülle.
Der zurückgegebene Arbeitswert enthält Resolution und Hülle genau einmal.
Die bisherige Variante ohne Callback liefert denselben Ausdruck und Arbeitswert.

`SourceEvaluationTrace.fromPlan(plan, charge)` verwendet denselben Callback
für die Resolution und jeden anschließenden Vorkommensbesuch. Bei gemeinsam
genutzten Teilgraphen bleibt die Resolution memoisiert; die synthetische
Auswertungsspur besucht jede Verwendung erneut. Ein Callback kann so ein
gemeinsames Arbeitsbudget, eine Deadline oder einen Abbruch durchsetzen.
Seine Ausnahme wird unverändert an den Aufrufer weitergegeben.

Die Trace-Sammlung prüft die Grenze von 10.000 Operationen auch unmittelbar
vor jedem Einfügen. Die Prüfung beim Eintritt in einen rekursiven Besuch
allein genügt nicht: Noch offene Eltern können nach ihren Kindern weitere
Operationen einfügen. Ein kleiner DAG kann dabei mehr ausgeführte Vorkommen
als verschiedene Knoten haben.

Diese APIs ändern die Transport- und Trace-Grenzen, nicht die mathematische
Bedeutung eines Rechenplans. `fromPlan` erzeugt weiterhin ausschließlich eine
synthetische Ausdrucksspur. Ein Java-Quelladapter muss seine tatsächlichen
Statement-Vorkommen einschließlich früher berechneter lokaler Werte selbst
liefern. Ein synthetischer Trace ist kein Ersatz für diesen Quellbeleg.

## Ausführbare Kontrollen

`JointComputationPlanTest` vergleicht den Ausdruck und Arbeitswert beider
Transportvarianten und stoppt vor dem Aufbau einer unbezahlten Ausgabehülle.
`SourceTraceSharingTest` prüft die gemeinsame Abrechnung von Resolution und
expandierten Besuchen, die unveränderte Weitergabe einer Callback-Ausnahme
sowie die vorhandenen Verträge für lokale Zwischenwerte.

Die Vorkommensregression akzeptiert 100 Ausgaben mit je 100 unären Operationen
und weist 84 Ausgaben mit je 120 Operationen ab. Die zweiten 10.080 Vorkommen
wurden zuvor trotz des memoisierten kleinen DAG nicht am Ende jedes
rekursiven Besuchs begrenzt. Es werden beide öffentlichen Trace-Einstiege
geprüft. Eine Gegenprobe entfernt ausschließlich die zusätzliche Prüfung
vor dem Einfügen: Dann schlägt genau diese Regression wegen der ausbleibenden
Ausnahme fehl. Mit wiederhergestellter Prüfung besteht der Java-25-Mavenlauf
mit allen zehn Tests der beiden genannten Klassen.

Die geänderten Produktions- und Testklassen beider Module werden zusätzlich
mit `-Xlint:all -Werror` kompiliert. Getrennte Ausgabeordner halten diese
schmale Warnungsprüfung vom vollständigen Reactor-Artefakt getrennt.

```sh
./mvnw -pl regelsuche-optimization-sdk -am \
  -Dtest=JointComputationPlanTest,SourceTraceSharingTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Die Kontrollen belegen Ressourcen- und Transportverträge. Sie enthalten
keine Laufzeitmessung und behaupten keine zusätzliche algebraische
Optimierungsfähigkeit.

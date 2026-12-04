# Block- und Tensorstruktur aus der Operatormatrix entdecken

Die begrenzte Suche erweitert den vorhandenen Residualplan um quellengesteuerte
Block- und Tensorproduktprädiktoren. Stand: 4. Dezember 2026.

## Hypothese und Vertrag

Eine Eingabematrix kann einen günstigen zweistufigen Tensorplan besitzen, auch
wenn Null-, Einheits-, Diagonal- und Tridiagonalprädiktoren dies nicht erfassen.
`StructuredOperatorSearch` erzeugt diese bisherigen Prädiktoren sowie
zusammenhängende und ineinander verschachtelte Blöcke. Die Standardgrammatik
leitet zulässige Blockbreiten aus den echten Teilern der Dimension ab.

Für jede Tensorbreite wird ein nichtverschwindender Quellblock an seinem ersten
von null verschiedenen Eintrag normiert. Die entsprechenden Quellkoordinaten
liefern den äußeren Faktor. Der Kandidat wird als
$(A\otimes I)(I\otimes B)$ ausgeführt. Er muss die Quelle nicht allein erklären:
der vorhandene exakte Rangalgorithmus erzeugt die Restkorrektur $UV$.

Der unabhängige bestehende Planprüfer expandiert die gesamte Identität
$F=P+UV$ auf der Originalquelle. Ein `PreparedOperator` führt den tatsächlich
verglichenen Plan aus. Der direkte Plan bleibt als starke Kontrolle verfügbar:
Null- und Einsmultiplikationen werden vermieden; identische Skalierungen derselben
Eingabekoordinate werden innerhalb einer Stufe wiederverwendet.

## Ausgeführter Vergleich

Der Consumer bildet unbekannte Quelldaten aus einer dichten $2\times2$-Matrix
und einer dichten $4\times4$-Matrix, ohne der Suche diese Faktoren mitzugeben.
Die zweite Kontrolle verändert danach einen einzigen Matrixeintrag um 17.
Alle Ausgaben auf acht weiteren Vektoren werden unabhängig direkt berechnet.
Acht zusätzliche dichte Zufallsmatrizen prüfen, dass ein verlierender Kandidat
den direkten Plan nicht verdrängt.

| Quelle | Direkte Anwendung | Bisherige Auswahl | Erweiterte Auswahl | Bisherige Erwerbsarbeit | Neue Erwerbsarbeit |
| --- | ---: | ---: | ---: | ---: | ---: |
| Tensorquelle, Ordnung acht | 120 | 100 | 78 | 25.049 | 28.641 |
| Quelle mit Einzelkorrektur | 120 | 110 | 87 | 25.345 | 29.388 |

Anwendungskosten zählen skalare Produkte und Additionen. Erwerbsarbeit ist der
separate deklarierte Arbeitszähler einschließlich Faktorisierung, verworfener
Vorschläge, Vorbereitung und Prüfung. Die beiden Einheiten werden nicht zu
einer vermeintlichen Amortisationszahl verrechnet. Die Messung belegt einen
Operationsvorteil nach Vorbereitung auf diesen Quellen, keinen allgemeinen
Laufzeitgewinn. Eine bekannte spezielle Tensorformel kann den Erwerb vermeiden.

## Nutzung und Grenzen

`StructuredOperatorSdk.discover` nimmt Originalmatrix, Policy, Budget und
Abbruchsignal entgegen. Der zurückgegebene Operator bietet `apply`, `plan`,
`cost` und `directCost`; der Plan kann erneut über `OperatorResidualPlans.verify`
gegen die Originalquelle geprüft werden. Rang- und Kandidatengrenzen gelten
auch für verworfene Vorschläge. Ein Abbruch liefert keinen vollständigen
Suchvergleich.

Die Grammatik ist endlich. Sie entdeckt weder jede mögliche Basis noch jede
mehrstufige Faktorisierung und implementiert nicht das asymptotische
Fourier-Ergebnis der Familie 379. Die Erweiterung ist ein ausführbarer
Baustein für nachprüfbare Strukturentdeckung.

```bash
mvn -B -ntp -pl regelsuche-math-algorithms,regelsuche-optimization-sdk -am test \
  -Dtest=StructuredOperatorSearchTest,OperatorResidualSearchTest,StructuredOperatorSdkTest,CertifiedFamilyConsumerTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Siehe auch: [bisheriger Residualvertrag](operator-residual-repair.md),
[Familienzertifikate](certified-family-design.md).

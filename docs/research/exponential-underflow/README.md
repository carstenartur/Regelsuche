# Gerundete Null bei äußeren Exponentialmodellen erhalten

## Ursache und Änderung

Der bisherige Vorhersagepfad von `OuterFunctionSearch` verwendete für `exp`
und `-exp` dieselbe streng positive Hilfsfunktion wie die inverse Transformation
beim Anpassen eines äußeren Logarithmus. Ein endliches, sehr negatives inneres
Ergebnis konnte dadurch zunächst auf null unterlaufen und anschließend als
`NaN` zurückgegeben werden. Der gedruckte Ausdruck und der native Vorhersager
hatten an diesen Stellen unterschiedliche Endlichkeitsmasken.

Die Vorhersagerichtung verwendet jetzt unmittelbar `Math.exp` beziehungsweise
sein negatives Ergebnis. Die vorhandene Prüfung des inneren Wertes und des
äußeren Ergebnisses bleibt erhalten: Überlauf und nichtendliche innere Werte
bleiben ungültig. Positive und negative Null sowie subnormale Ergebnisse
werden nicht künstlich verworfen.

Die **inverse Transformation für einen äußeren Logarithmus bleibt streng
positiv**. Ein bei der Erzeugung der Anpassungsantworten auf null unterlaufender
Exponentialwert wäre dort keine brauchbare invertierbare Transformation.
Es wird kein Vorhersagewert begrenzt und kein Mess- oder Prüfwert geändert.

## Kontrollen

Die neue `OuterFunctionUnderflowTest` passt echte positive und negative
Exponentialmodelle an konstruierten endlichen Trainingsdaten an. Sie prüft
anschließend die gerundete Null bei einer weit entfernten endlichen Eingabe,
deren Vorzeichen, subnormale Ergebnisse, unverändert ungültigen Überlauf und
die separate Ablehnung einer unterlaufenden inversen Logarithmustransformation.

Vor der Produktionsänderung schlugen genau die beiden Prüfungen der Nullwerte
fehl: positive Null wurde zu `NaN`, negative Null verlor ebenfalls ihren
Vertrag. Die Kontrolle der inversen Transformation bestand bereits.
Nach der Änderung bestanden diese drei Prüfungen und die vorhandenen
20 Prüfungen stabiler Formelkandidaten sowie beide SDK-Prüfungen äußerer
Funktionen. Die betroffenen Produktions- und Testquellen wurden dabei mit
den regulären strengen Maven-Compilerprüfungen kompiliert.

Reproduktion mit Java 25 und Maven aus dem Repository-Stamm:

```bash
mvn -B -ntp -pl regelsuche-discovery-sdk -am \
  -Dtest=OuterFunctionUnderflowTest,StableFormulaCandidatesTest,ScientificOuterFunctionTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Ein vorhandener lokaler Maven-Cache kann mit `-o` und
`-Dmaven.repo.local=/pfad/zum/cache` verwendet werden.

Auch der vollständige Testlauf des ausgewählten SDK-Reaktors mit
`mvn -o -B -ntp -pl regelsuche-discovery-sdk -am test` bestand:
869 Testberichte enthalten 5.059 gemeldete Tests, davon 84 übersprungen,
ohne Fehler oder Fehlschläge. Damit wurden 4.975 Tests erfolgreich ausgeführt.
Der Lauf umfasst die zwölf Module des SDK-Reaktors; die vollständigen
Anwendungs- und Docker-Prüfungen sind ein eigenes CI-Gate.
Die übersprungenen Suiten und der Hash des vollständigen Protokolls stehen in
[`reactor-verification.json`](evidence/reactor-verification.json); das
komprimierte [Protokoll](evidence/underflow-reactor-tests.log.gz) ist beigefügt.

## Aussagegrenzen

Dies ist eine Korrektur der numerischen Vorhersage. Sie beweist weder das
gefundene mathematische Gesetz noch eine Verbesserung eines Wettbewerbsscores.
Insbesondere kann eine gerundete Null bei sehr kleinen Zielwerten eine absolute
numerische Toleranz erfüllen, obwohl die symbolische Formel weiterhin falsch ist.

Die historischen Quellen, eingefrorenen Modelle und bisherigen Ergebnisse
bleiben unverändert. Ein Vergleich mit dem neuen Vorhersagevertrag muss einen
eigenen Quellstand und eigene Ergebnisse verwenden. Der getrennte Vergleich
mit zusätzlich aktivierten stabilen Formelkandidaten darf nicht mit dieser
Änderung gleichgesetzt werden.

Primärreferenz: [Java 25, `Math.exp`](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Math.html#exp(double)).

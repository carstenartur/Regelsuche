# Log-Integral: kanonische Paarbasis bei zusätzlichen Seeds

Der SDK-Test auf [`95ea2734`](https://github.com/carstenartur/Regelsuche/commit/95ea27347dd378a42e3ffb490cc36ae745f6d678)
scheiterte im [ursprünglichen Git-free-Lauf](https://github.com/carstenartur/Regelsuche/actions/runs/48989249445/job/150680062420).
Transportierbare Horner-Polynome liefern zusätzliche Seeds. Diese verschoben
kanonische Paarungen nach hinten. Im konstruierten Acht-Seed-Fall bleibt `x²`
am nullbasierten Index 10 des Zwölferpräfixes; die benötigte Paarung folgt
jedoch erst als 74. Strukturversuch und liegt damit außerhalb des unveränderten
Budgets von 64 Versuchen. Andere kanonische Terme fallen außerdem aus dem Präfix.

Die Singletonreihenfolge bleibt erhalten. Danach werden Paare des eigenen
kanonischen Zwölferpräfixes versucht, anschließend zusätzliche Paare des
bisherigen gemischten Präfixes mit verbleibender Arbeit. Bereits versuchte
kanonische Paare werden übersprungen. Jeder echte Versuch durchläuft denselben
Strukturzähler; Grenzen und numerische Prüfschwellen bleiben unverändert.
Mehr Singletons lassen weiterhin weniger Paarversuche zu. Die Korrektur
garantiert deshalb keine monotone Erhaltung aller bisherigen Treffer.

## Gebundene Prüfung

| Kontrolle | Ergebnis |
| --- | --- |
| Unveränderter SDK-Test und konstruierter Acht-Seed-Fall mit altem Provider | Beide reproduzieren `NoSuchElementException` |
| Korrigierter Provider | 18 Kern-, 4 SDK- und 4 Codeverweisprüfungen erfolgreich, keine Auslassung |
| Standardbudget mit acht affinen Seeds | Gemischter Log-Integrand und unabhängige Vorhersagen wieder verfügbar; höchstens 64 Versuche |
| Optionale Seedkombination | Bei ausdrücklich konfigurierten 88 Versuchen noch nicht, beim 89. Versuch vorhanden |
| Leere beziehungsweise doppelte kanonische Seeds | Genau 86 Versuche und `COMPLETED`, keine doppelte Paararbeit |

Die [Quellen- und Laufzeitbindung](qualification.json) enthält getrennte alte
und neue Klassenverzeichnisse, die tatsächliche Classpathreihenfolge,
Java-25-Kompilierung mit `-Xlint:all -Werror`, JAR-Prüfsummen und alle Befehle.
Die 15 vorhandenen Produkt-JARs bleiben bytegleich; ihre Modul-Javaquellen
stimmen mit `95ea2734` überein. Das [vollständige Archiv](complete-evidence.zip)
und sein [Inventar](archive-manifest.json) bewahren Originalquellen, Klassen,
Logs, JUnit-XML und Klassenladebelege. Der spätere Befundlink im Strategieindex
ändert keine geprüfte Codeverweismarkierung.

Diese Prüfung ersetzt keine vollständige Produkt-CI und ändert keinen
historischen Studienwert oder Wettbewerbsschluss. Checkout-Wiederholung:

```sh
mvn -pl regelsuche-math-algorithms,regelsuche-discovery-sdk -am \
  -Dtest=LogIntegralEquationCandidatesTest,LogIntegralDiscoveryTest,StrategyCodeReferencesTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

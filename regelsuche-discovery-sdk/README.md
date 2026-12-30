# Regelsuche Discovery SDK

Headless Java-25-Fassade für eigene begrenzte mathematische
`DiscoveryDomain<State, Candidate, Certificate>`-Implementierungen.

Die wichtigsten Einstiegstypen sind `DiscoveryDomainBuilder`,
`RegelsucheDiscovery`, `DiscoveryRun`, `DiscoveryRunAssertions`,
`DiscoveryDomainProvider` und `DiscoveryDomainCatalog`. Vereinfachte
Verdrahtung ändert keine mathematische Aussage: `CONFIRMED` erfordert weiterhin
einen expliziten Evaluator und ein Zertifikat; ein leerer Gegenbeispielfund ist
kein Beweis.

## Mit dem veröffentlichten SDK beginnen

Das veröffentlichte Discovery SDK **0.5.5** ist als
`io.github.carstenartur:regelsuche-discovery-sdk:0.5.5` in Maven Central verfügbar.
Der [Maven-Quickstart](../docs/java-sdk-quickstart.md) und das vollständige
[Gleichungs-Tutorial](../docs/tutorials/equation-discovery.md) verwenden diese
Release-Version. Das unabhängige [Beispielpaket](../reproduction/software/)
benötigt keinen Build des Regelsuche-Quellprojekts.

## Formelsuche im Entwicklungsstand

Mit `RegelsucheDiscovery.equations()` legst du Suchverfahren und zulässige
Formeln getrennt fest. Das folgende Beispiel erlaubt nur Addition und
Multiplikation. Die Suche darf weiterhin Zahlen als Koeffizienten anpassen.

```java
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.math.algorithms.scientific.SearchProfile;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;

// x enthält die Eingabespalten jeder Messung und y die zugehörigen Zielwerte.
var search = RegelsucheDiscovery.equations()
    .profile(SearchProfile.SYMBOLIC_REGRESSION)
    .allowedOperators(FormulaOperator.ADD, FormulaOperator.MULTIPLY)
    .preferredOperators(FormulaOperator.MULTIPLY)
    .allowedConstants()
    .build();
var result = search.discover(x, y);
```

Ohne `allowedOperators` oder `allowedConstants` gibt es für die jeweilige
Gruppe keine Einschränkung. Eine leere Auswahl schließt die ganze Gruppe aus.
`preferredOperators` priorisiert erlaubte Operatoren. Die Reihenfolge
garantiert keinen Treffer. Mit `domains scientific list` erhältst du den
Katalog für [SDK, Kommandozeile und Workbench](../docs/search-clients.md).

## Eine eigene Domäne aus dem Quellcheckout starten

Der aktuelle Entwicklungsstand ist **0.5.6-SNAPSHOT**. Mit JDK 25, Maven 3.9.9
oder neuer aus der 3.x-Linie und Python 3 zuerst dessen SDK-Module und BOM im
Repository-Stamm installieren und dann das eigenständige Projekt erzeugen:

```bash
mvn -pl regelsuche-discovery-sdk,regelsuche-bom -am install
python3 scripts/create-student-discovery-domain.py \
  --output ../my-first-regelsuche-domain
```

Der Generator erzeugt ein Maven-Projekt und übernimmt die SDK-Version seiner
Vorlage. Der installierte Entwicklungsstand wird ausdrücklich ausgewählt:

```bash
cd ../my-first-regelsuche-domain
mvn --batch-mode --no-transfer-progress clean verify \
  -Dregelsuche.repository="file://${HOME}/.m2/repository" \
  -Dregelsuche.version=0.5.6-SNAPSHOT \
  -Dregelsuche.snapshots.enabled=true
java -cp "target/classes:target/dependency/*" org.example.discovery.GeometricSequenceExample
```

Der Java-Einstieg entspricht dem Standardpaket des Generators. Bei
`--package` mit einem anderen Wert muss der Klassenname dieses Paket verwenden.
Unter Windows trennt `;` die Classpath-Einträge. Maven lädt weitere
Abhängigkeiten beim ersten Build.

Bei einem SDK-Archiv bleiben dessen Version und Release-/Snapshot-Einstellung
maßgeblich; als Repository dient der absolute `file:`-URI seines entpackten
`repository/`. Die [Starter-Anleitung](../docs/java-discovery-sdk.md#eigenständiges-starterprojekt-erzeugen)
beschreibt die Overrides und die Consumer-Prüfung.

Die Consumer-CI baut sowohl das gepflegte externe Beispiel als auch einen
frisch erzeugten Starter gegen die isoliert veröffentlichten SDK-Artefakte.
Die zusätzlichen Generator-Dateisystemtests ersetzen nicht den echten Java-Build.

Quickstart, Assertions, ServiceLoader-SPI, Generator und externer Consumer:
[`docs/java-discovery-sdk.md`](../docs/java-discovery-sdk.md).

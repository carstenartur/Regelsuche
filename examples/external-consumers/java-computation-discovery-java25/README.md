# Typisierte Computation-Discovery aus dem gebauten SDK

Dieses eigenständige Beispiel deklariert ausschließlich `regelsuche-discovery-sdk`.
Der Optimizer kommt über dessen reale Laufzeitabhängigkeit. Es prüft, dass Provider
und Optimizer aus JARs geladen werden, findet `java-computation@v1` über den
ServiceLoader und führt danach den normalen Discovery- und CLI-Weg aus.
Die Eingabe ist eine explizite Polynombasis von GF(16), unabhängig von Bouncy Castle.

```bash
gradle run -PregelsucheRepository=/absoluter/pfad/repository -PregelsucheVersion=VERSION
```

Alternativ mit dem Maven-Archiv:

```bash
mvn -Dregelsuche.repository=file:/absoluter/pfad/repository -Dregelsuche.version=VERSION package
java -cp 'target/classes:target/dependency/*' example.JavaComputationDiscovery
```

Unter Windows ist das Classpath-Trennzeichen `;`. Erfolg verlangt
`packaged-provider=VERIFIED`, `computation=CONFIRMED` und `outcome=CONFIRMED`.
Das Modellzertifikat autorisiert keine Änderung von Java-Quellcode.

[QUALIFICATION.json](QUALIFICATION.json) dokumentiert den tatsächlich aus einem
SDK-Archiv geprüften Quellstand, dessen leere Consumer-Caches und die JAR-Hashes.

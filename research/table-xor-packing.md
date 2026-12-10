# Geprüfte Bytepackung für allgemeine XOR-Tabellenreduktionen

`TableXorPacking` liefert einen kleinen, portablen Layoutbeleg für die
Kontraktion

```text
Y[output, position] = XOR_input T[u8(C[output, input])][u8(X[input, position])]
```

Der Aufrufer kann bis zu vier fertige Lookupbytes an dieselbe Eingabeposition
in die disjunkten Bytebereiche eines Java-`int` packen. Ein Wort-XOR berechnet
dann die vier unabhängigen Teilsummen zugleich. Das funktioniert für
beliebige Byteeinträge der Tabelle: weder ein endlicher Körper noch eine
lineare Lookupabbildung wird vorausgesetzt.

## Identität und unabhängige Prüfung

Für `k` Bytewerte mit `1 <= k <= 4` sei

```text
pack(b) = OR_output (u8(b[output]) << (8 * output))
```

Die Bytebereiche überlappen sich nicht. Deshalb gilt für beliebige
Bytevektoren `a` und `b`:

```text
pack(a) XOR pack(b) = pack(a XOR b)
u8((byte) (pack(a) >>> (8 * output))) = u8(a[output])
```

Die erste Gleichung lässt sich über jede endliche Folge von Eingabetermen
anwenden. Die Lookupfunktion wird jeweils vor dem Packen ausgewertet; die
Aussage setzt keine Identität wie `T[a XOR b] == T[a] XOR T[b]` voraus.
Die letzte Lane kann das Vorzeichenbit des `int` enthalten. Zur Extraktion
wird daher ausdrücklich `>>>` verwendet.

Der Prüfer ruft die Plansuche nicht auf. Er bindet den Beleg an den
vollständigen ursprünglichen `TableXorReduction`-Deskriptor und die
erforderlichen Guards, prüft die geordneten disjunkten Masken, alle 256
Byteprojektionen jeder Lane und sämtliche vier XOR-Belegungen jedes Bits.
Die feste Breite begrenzt diese Prüfung auf höchstens vier Lanes.

## Kern und SDK

Der Kern stellt bereit:

```java
TableXorPacking.plan(source, maximumOutputCount);  // Optional<Plan>
TableXorPacking.verify(source, plan);             // boolean
```

`Plan` enthält `source()`, die unveränderlichen `shifts()` und die
unveränderlichen `guards()`. Die Shifts sind der entsprechende Präfix von
`[0, 8, 16, 24]`. Ein Layout der Kapazität vier gilt für jede tatsächliche
Ausgabezahl von eins bis vier, wobei stets der gleich lange Lane-Präfix
verwendet wird. Die Quelltextintegration muss diese Kapazitätsgrenze prüfen.

Die dünne Fassade `TableXorReductionSdk` bietet dieselben Operationen als
`packedOutputPlan(source, maximumOutputCount)` und
`verifyPackedOutput(source, plan)` an. Es gibt keinen Bibliotheks- oder
Methodennamen im mathematischen Beleg und keine Abhängigkeit von einem
bestimmten Java-Emitter.

## Pflichten einer Quelltextintegration

Der Beleg übernimmt die fünf vorhandenen Guards von
`TableXorLoopInterchange`:

- Ein positiver Inputcount erlaubt die Initialisierung aus dem ersten Term.
- Alle Zugriffe, Grenzen und Indexrechnungen sind gültig. Dazu gehören
  sämtliche in die Vorbereitung verschobenen Tabellenzugriffe, auch für
  Bytewerte, die die konkreten Eingabedaten später nicht enthalten.
- Eingaben, Tabelle, Koeffizienten, Adressen und Grenzen bleiben während
  des Aufrufs stabil.
- Alle Ausgabezellen sind voneinander und von den gelesenen Daten getrennt.
- Zwischenzustände, zusätzliche Effekte, Callbacks und volatile Zugriffe
  werden nicht beobachtet.

Zusätzlich gilt `1 <= actualOutputCount <= plan.shifts().size()`. Eine
Integration muss ihren tatsächlich ausgegebenen Code und diese Bedingungen
an die ursprünglichen Bindungen knüpfen. Ein Layoutbeleg allein qualifiziert
keine beliebige Java-Umschreibung. Wo die Bedingungen fehlen, bleibt die
ursprüngliche Ausführung erforderlich.

Die vorhandene `preparePackedParity`-API bleibt erhalten. Sie kompiliert und
führt einen konkreten, zusätzlich als linear geprüften Byteabbildungssnapshot
aus. Der neue Beleg betrifft nur die allgemeinere Pack-/XOR-Identität und
kann auch einen eigenständigen Java-Ausgabepfad begründen. Seine Aussagen
über Laufzeit, Allokation und eine günstige Mindestlänge müssen in diesem
konkreten Ausgabepfad separat gemessen werden.

## Prüfbeispiele

Die Tests vergleichen den Layoutpfad mit der unabhängigen
`TableXorContraction` für alle acht gültigen Kombinationen aus Achsreihenfolge
und Speicherinitialisierung. Für jede Kapazität werden sämtliche zulässigen
positiven Ausgabezahlen geprüft. Die konkrete Tabelle
`(7 + 17 * coefficient + value * value) mod 256` ist nicht linear und hat
bereits bei Inputnull einen Nichtnullwert; sie wird vom bestehenden linearen
Paritätscompiler abgewiesen. Alle 256 Bytewerte, negative Java-Bytes und die
oberste Wortlane sind enthalten. Veränderte Quelle, fehlende Guards,
überlappende oder vertauschte Lanes und Java-Shift-Wraparound werden verworfen.

```sh
mvn -pl regelsuche-optimization-sdk -am test \
  -Dtest=TableXorPackingTest,TableXorPackingSdkTest,PackedParityPlanTest,TableXorReductionSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Diese Tests belegen die allgemeine Identität und die SDK-Weiterleitung.
Die früheren [Backblaze-Messungen](../../research/benchmarks/backblaze-packed-parity/README.md)
bleiben eigene Messungen des dort dokumentierten Verbrauchers.

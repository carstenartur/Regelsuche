# Wiederverwendung mit erhaltenen Effekten und Byte-Snapshots

## Hypothese und Vertrag

Eine wiederholte deterministische Wertberechnung kann durch eine frische Kopie
ihres früheren Ergebnisses ersetzt werden, während ihre vorgeschalteten Prüfungen
an jeder ursprünglichen Aufrufposition erhalten bleiben. Gleiche Argumentreferenzen
reichen nicht: Der Nachweis benötigt gleiche vollständige Eingabewerte und sämtliche
veränderlichen Zustandsabhängigkeiten der Berechnung.

`EffectPreservingReuse` beschreibt geordnete `Snapshot`, `Effect` und `Compute`
Ereignisse. Die Suche schlägt für gleiche, bereits verfügbare Wertterme `Copy` vor.
Der unabhängige Prüfer rekonstruiert beide Wertgraphen und vergleicht jeden
Quellslot. Er erlaubt ausschließlich den Austausch eines `Compute` durch eine
frische, abgetrennte Ergebniskopie. Snapshots und opake Effekte bleiben erhalten;
auch ihre Argumente müssen dieselben Werte besitzen. Die unveränderliche
`Verified`-Quittung entsteht ausschließlich nach vollständiger Prüfung.

Der Mathematikkern beweist keine Java-Reinheit. Der Consumer muss insbesondere
Determinismus, vollständige Zustandsabhängigkeiten, stabile Arrayinhalte,
unbeobachtete Identität und unveränderte Ausnahmen aus der tatsächlichen Quelle
belegen. Ressourcenverbrauch und eine mögliche Beschleunigung sind eigene Fragen.
Suche, Symboltransporte und unabhängige Prüfung teilen einen Arbeits-, Speicher-
und Zeitetat; Abbruch liefert keine Quittung.

## Quelladapter in Sandbox

Der erste generische Adapter untersucht private statische Bytearray-Helfer.
Er erhält die ursprüngliche frische Ergebnisallokation und eine Folge zustandsbehafteter,
statisch gebundener Prüfaufrufe. Ein eigener Quellaudit schließt Stack-Inspektion,
unaufgelöste Callbacks und unbekannte Klasseninitialisierung im Prüfpräfix aus:
Ein Prüfaufruf darf seine Entscheidung nicht aus dem Namen des neu erzeugten
Helferframes ableiten. Der nachfolgende primitive Rechenkörper darf
nur die eigenen Ergebniszellen und lokale primitive Variablen verändern. Die
Eingaben müssen aufruflokal und bis zur Wiederverwendung unverändert und
nicht entkommen sein. Unbekannte Aufrufe, zusätzliche Arrayaliase,
Identitätsbeobachtungen und veränderliche statische Daten sperren die Anwendung.

Der erzeugte private Helfer führt den Prüfpräfix erneut aus und kopiert danach
den früheren Wert in ein neues Ergebnisarray. Der Originalkörper bleibt als
Null-Fallback erhalten. Eine getrennte Prüfung rekonstruiert den tatsächlich
ausgegebenen Helfer, die Effektbindungen, den Fallback und `System.arraycopy`.
Die bestehende strukturelle Java-Änderung bindet alle Quellen und Binärabhängigkeiten
für gemeinsames Preview, Apply und Undo. Bibliotheks- oder Methodennamen sind keine
Freigabekriterien.

## Warum SNTRU Prime eine zusätzliche Pflicht liefert

Untersucht wurde Bouncy Castle `bcgit/bc-java` am Commit
`156bb51e412b7a2d087282b0fd53c2122a2653ef`.

Im Generator berechnen `innerHCHash` und `innerSSHash` denselben Präfix 3 mit
dem privaten `encR`. `Utils.getHashWithPrefix` kopiert beide Eingaben in ein
gemeinsames Array **vor** der Konstruktion des `SHA512Digest`. Dessen Konstruktor
ruft `CryptoServicesRegistrar.checkConstraints` auf. Ein registrierter Callback
darf werfen und beliebigen Java-Code ausführen. Einfaches Entfernen des zweiten
Hilfsaufrufs würde deshalb eine vorhandene Prüfung entfernen.

Auch das alleinige Erhalten des Konstruktors genügt noch nicht als Reinheitsbeweis:
`LongDigest.K` ist ein paketweit sichtbares `static final long[]`. Die Referenz
ist final, der Inhalt ist veränderlich. Code im selben Paket kann die Tabelle
zwischen zwei Berechnungen ändern. Der allgemeine Beleg muss diese Abhängigkeit
als eigenen Snapshot erfassen oder ihre Stabilität tatsächlich beweisen. Eine
Quellhash-Whitelist oder gleichbleibende Testausgaben ersetzt das nicht.

Im Extractor verändert `updateDiffMask(encR, ..., mask)` das Eingabearray zwischen
den ähnlich aussehenden Hashaufrufen. Dieser Fall muss unabhängig von den
Callbackfragen als Gegenbeispiel erhalten bleiben.

Quellen:

- [Generator](https://github.com/bcgit/bc-java/blob/156bb51e412b7a2d087282b0fd53c2122a2653ef/core/src/main/java/org/bouncycastle/pqc/crypto/ntruprime/SNTRUPrimeKEMGenerator.java)
- [Hash-Helfer und Snapshot-Reihenfolge](https://github.com/bcgit/bc-java/blob/156bb51e412b7a2d087282b0fd53c2122a2653ef/core/src/main/java/org/bouncycastle/pqc/crypto/ntruprime/Utils.java)
- [SHA-512-Konstruktor](https://github.com/bcgit/bc-java/blob/156bb51e412b7a2d087282b0fd53c2122a2653ef/core/src/main/java/org/bouncycastle/crypto/digests/SHA512Digest.java)
- [Veränderliche Rundentabelle](https://github.com/bcgit/bc-java/blob/156bb51e412b7a2d087282b0fd53c2122a2653ef/core/src/main/java/org/bouncycastle/crypto/digests/LongDigest.java)
- [Extractor mit Eingabemutation](https://github.com/bcgit/bc-java/blob/156bb51e412b7a2d087282b0fd53c2122a2653ef/core/src/main/java/org/bouncycastle/pqc/crypto/ntruprime/SNTRUPrimeKEMExtractor.java)

## Konkatenation und segmentiertes Lesen

`ByteSequenceSegments` prüft unabhängig von einer konkreten Hashbibliothek, ob
zwei Listen von Quellbereichen exakt dieselbe geordnete Bytefolge beschreiben.
Jeder Bereich bindet Wertversion, Kapazität, Offset und Länge. Teilungen und
Zusammenführungen benachbarter Bereiche sind zulässig; Vertauschungen, andere
Versionen und ungültige Bereiche werden verworfen. Ein lineares Verfahren über
die Segmentgrenzen benötigt keinen Speicher proportional zur Nutzlast. Der
Gesamtbereich bleibt auf die gültige Java-Arraylänge begrenzt.

Dieser Nachweis allein erlaubt keine Umstellung von `update(concat)` auf mehrere
`update(segment)`-Aufrufe. Zusätzlich muss der Quelladapter belegen, dass die
konkrete Zustandsmaschine unabhängig von der Segmentierung dieselbe Verarbeitung
ausführt und dass die gelesenen Daten den ursprünglichen Snapshots entsprechen.
Im SNTRU-Helfer würden direkte spätere Eingabelesezugriffe über den Konstruktor-
Callback hinweg verschoben. Für geliehene, vom Callback erreichbare Eingaben
ist das ohne weitere Eigentums- oder Snapshotbelege unzulässig.

## Ausführbare Kontrollen und Folgerung

Die Maven-Tests führen eine unabhängige SHA-256-Auswertung der Ereignisprogramme
aus. Sie prüfen alle drei möglichen werfenden Callbackpräfixe, frische
Ergebnisidentität, geänderte Eingaben und Konstantentabellen, ungültige Quellen,
Abbruch und die exakte Arbeitsbudgetgrenze. Der Segmenttest vergleicht alle
258 Aufteilungspunkte einer 257-Byte-Nachricht einschließlich SHA-512-
Blockgrenzen mit tatsächlich segmentierten JDK-Aufrufen. Er prüft außerdem
2.147.483.647 symbolische Bytes ohne Nutzlastallokation sowie den unmittelbaren
Überlauffall. Die SDK-Fassaden delegieren an dieselben Prüfungen.

```sh
mvn -pl regelsuche-optimization-sdk -am \
  -Dtest=EffectPreservingReuseTest,ByteSequenceSegmentsTest,EffectPreservingReuseSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Die neue Fähigkeit ist ein allgemeiner Effekt-/Wertnachweis mit einem begrenzten
Java-Quelladapter und einem zusätzlichen Bytefolgebeleg. Eine automatische
Freigabe der aktuellen SHA-512-Implementierung oder eine gemessene
SNTRU-Prime-Beschleunigung ist daraus noch nicht abgeleitet.

# Geprüfte Initialisierung wiederverwendeter Arbeitspuffer

`ScratchReuse` beschreibt aufeinanderfolgende Entleiher eines privaten,
ursprünglich mit null initialisierten Arrays. Jede Operation liefert eine
geordnete Folge aus sicher ausgeführten Schreibzugriffen und konservativen
Mengen möglicherweise gelesener Zellen. Es handelt sich um einen
Initialisierungsvertrag, nicht um eine Java-Speicher- oder Nebenwirkungsanalyse.

Eine Zelle, die kein Entleiher schreibt, bleibt dauerhaft null. Jede andere
Zelle muss vor dem ersten möglichen Lesen innerhalb eines Entleihers sicher
überschrieben oder beim Eintritt auf null gesetzt werden. `search` berechnet
eine ausreichende Resetmenge. `verify` rekonstruiert die veränderlichen Zellen
und prüft sämtliche Spuren unabhängig. Nur der Prüfer konstruiert `Verified`.
Unveränderliche Listen binden den Beleg an den vollständigen Zugriffseingang.

Die Quellenprojektion muss garantieren, dass die Entleiher sich nicht
überlappen, die Referenz weder behalten noch anderweitig beobachten, keine
verborgenen Aliase bestehen und jede mögliche Ausführung durch die
Schreib-/Lesespur abgedeckt ist. Bei bedingten Zugriffen sind nur auf allen
fortgesetzten Pfaden ausgeführte Schreibzugriffe sicher. Eine Schleife darf
nur nach belegter endlicher Indexentwicklung als sichere Initialisierung
ausgerollt werden. Der Kern leitet solche Tatsachen nicht aus vom Consumer
gewählten Namen ab.

Alle Arbeits-, Zell-, Zeit- und Abbruchgrenzen gelten auch für erfolglose
Versuche und den unabhängigen Replay. Ein Abbruch liefert keinen Beleg.
Thread-Unterbrechungen bleiben gesetzt. Für den Java-Consumer ist außerdem
zu dokumentieren, dass die Verschiebung einer Allokation die zeitliche
Beobachtung von Speichermangel verändern kann.

## Ausführbare Kontrollen

`ScratchReuseTest` vergleicht 4.096 vollständige Zugriffsspuren auf zwei Zellen
unter jeder der vier möglichen Resetmengen mit einem separaten Interpreter.
Der Interpreter führt den ersten Aufruf mit einem frischen Array aus und
vergleicht dessen beobachtete Werte mit einer zweiten Ausführung auf dem
zurückbehaltenen, gemäß Plan zurückgesetzten Array. Weitere Tests ergänzen
mehrere Entleiher, unveränderliche Nullzellen, absichtlich fehlerhafte
Initialisierungen und alle Ressourcengrenzen. `ScratchReuseSdkTest` prüft den
unveränderten Transport und den separaten Wiedereintritt in den Prüfer.

```sh
mvn -pl regelsuche-math-algorithms -Dtest=ScratchReuseTest test
mvn -pl regelsuche-optimization-sdk -Dtest=ScratchReuseSdkTest test
```

Diese Kontrollen begründen die Initialisierungsrelation. Sie enthalten keine
Behauptung über Allokationsmengen einer konkreten JVM oder die Geschwindigkeit
eines vollständigen KEM-Aufrufs.

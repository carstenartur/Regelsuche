# SNTRU: private Hash-Eingaben reichen nicht als Effektbeleg

Untersuchung vom 10. Dezember 2026 auf
`bcgit/bc-java@156bb51e412b7a2d087282b0fd53c2122a2653ef`.

## Hypothese und konkreter Kandidat

Bei vier Hash-Aufrufen der SNTRU-Kapselung entstehen Präfix und Nutzdaten in
privaten Arrays des aufrufenden Verfahrens. SHA-512 kann beide Segmente
nacheinander aufnehmen und dabei den verketteten Eingabepuffer vermeiden.
Der Kandidat erhält sämtliche fünf SHA-512-Konstruktoren und die fünf
zugehörigen `ANY`-Constraints-Checks. Der erste Hash von
`publicKey.getEncoded()` behält seine ursprüngliche Snapshot-Hilfsmethode.
Doppelte Digest-Berechnungen werden nicht entfernt.

Der konkrete Kandidat ist unter einer gewöhnlichen, vom Hilfsmethoden-Frame
unabhängigen Policy ausführbar. Er ist **keine allgemein semantikgleiche
Quelltransformation**. Die neu benannte Hilfsmethode kann von der installierten
Policy im Stack erkannt werden. Eine Policy, die nur bei diesem Namen wirft,
unterscheidet Original und Kandidat im vollständigen KEM für alle sechs
Parametersätze. Die allgemeine Freigabe wird deshalb verworfen.

## Vollständige Qualifikation

Die portable Sandbox-Maven/JUnit-Reproduktion lädt den genauen Upstream-Pin
mit dem gemeinsamen JGit-Fixture und kompiliert getrennte Original- und
Kandidatenumgebungen mit Java-8-Kompatibilität. Sie besteht aus:

- Sechs BC-Tests: Blockgrenzen, ursprüngliche Checks und Throw-Positionen,
  veränderte geliehene Eingabe, Frame-Beobachtung, vollständiges KEM und
  veränderliche SHA-512-Konstanten. Die Tests sind in den beiden passenden
  `AllTests` registriert.
- Zwölf deterministischen Vergleichen von Keygen, Kapselung und
  Entkapselung über sntrup653/761/857/953/1013/1277 mit zwei Schlüsselseeds.
- 36 veränderten Ciphertextfällen mit identischen Implizit-Abweisungswerten.
- 30 Vergleichen aller fünf werfenden Checkpositionen über die sechs
  Parametersätze, einschließlich der Identität des geworfenen Markers.
- Sechs mutierenden `getEncoded()`-Callbacks: Der ausgelagerte Puffer darf
  von der Policy verändert werden. Der beibehaltene Snapshot liefert
  weiterhin die ursprüngliche Beobachtung.
- Sechs tatsächlich unterschiedlichen Ergebnissen unter einer
  Frame-beobachtenden Policy. Diese Gegenbeispiele sind ein
  Ablehnungsbeleg und werden nicht als bestandene Äquivalenz ausgegeben.

Die Routine für SHA-512 enthält außerdem einen eigenständigen Gegenbeleg
gegen pauschales Hash-CSE: `LongDigest.K` ist eine paketweit erreichbare
finale Referenz auf veränderliche Inhalte. Eine Policy verändert einen
Eintrag vor dem zweiten Digest, worauf dieselbe Nachricht einen anderen
Wert liefert. Das Wiederholen nur des Checks würde die fehlende zweite
Berechnung nicht ersetzen.

In der Entkapselung gibt es eine weitere, unabhängige Quelle: Vor dem zweiten
scheinbar gleichen Hash wird `encR` durch `updateDiffMask` verändert. Der
Hash muss bei der impliziten Abweisung diesen neuen Inhalt sehen. Gleichheit
der Arrayreferenz oder der Quellschreibweise ist kein stabiler Wert-Snapshot.

## Vollständige Encaps-Messung

Gemessen wurde `generateEncapsulated` einschließlich Übernahme von Secret
und Ciphertext, mit vorbereitetem öffentlichen Schlüssel und 16 festen
Zufallsströmen je Parametersatz. Die gewöhnliche Standardpolicy ist Teil
dieses eingeschränkten Experiments. Jeder Fork vergleicht zuvor alle
Ausgaben und prüft unveränderte Eingaben sowie Bytecode-/Eingabebelege.

| Parametersatz | Originalzeit, µs | Kandidatenzeit, µs | Allokationsmittel vorher → nachher, Byte/Aufruf |
| --- | ---: | ---: | ---: |
| sntrup653 | 208,01 | 216,10 | 44.202 → 42.822 |
| sntrup761 | 243,78 | 245,20 | 50.446 → 48.878 |
| sntrup857 | 281,11 | 293,57 | 56.567 → 54.812 |
| sntrup953 | 339,66 | 346,01 | 62.903 → 61.014 |
| sntrup1013 | 369,68 | 403,12 | 67.027 → 65.113 |
| sntrup1277 | 526,74 | 534,48 | 83.816 → 81.087 |

Die lokalen JMH-Läufe verwenden Java 25.0.5, zwei Forks und je drei
Aufwärm- sowie fünf Messiterationen von 500 ms in einem abgesprochenen
ruhigen Fenster. Sämtliche Zeitintervalle überlappen; die Mittelwerte sind
um 0,58–9,05 % höher. Auch die Intervalle der ungefähr drei Prozent
niedrigeren Allokationsmittel überlappen. Dieser kurze Lauf belegt somit
keinen vollständigen Encaps-Nutzen. Er rechtfertigt keine Auswahl des
Kandidaten, auch nicht allein für die eingeschränkte Standardpolicy.

## Konsequenz und Artefakte

Die generische Quellprüfung muss vollständigen Zustand, private Speicher,
unveränderte Eingaben und die tatsächlichen Effektbeobachtungen erklären.
Ein feststehender Digest-Name, eine finale Arrayreferenz, gleiche Argumente
oder erhaltene Konstruktoranzahlen ersetzen diese Pflichten nicht. Ein
abstrakter Effektplan darf die unabhängige Quellprüfung nicht umgehen.

Der Kandidat bleibt als reproduzierbarer bedingter Versuch erhalten;
`selection=rejected-unconditional-policy` ist die ausdrückliche Entscheidung.
Das doppelte Hash-CSE bleibt wegen veränderlichem `K` und dem geänderten
`encR` gesperrt.

Lokaler BC-Commit: `cad25cf`; Sandbox-Reproduktion: `b12dd32`.
Die vollständigen Quell-/Bytecodebelege, alle sechs Messreihen mit
Intervallen und die Rohdaten liegen in Sandbox unter
`qa/math-optimization/results/2026-12-10-current-sntru/`.
SHA-256 von `evidence.zip`:
`e82a13b58316ccef591a689fc5dd43d386f959da218a83c765bedb2daca44c8a`.
Die mitgelieferten Java/JGit-Fixtures reproduzieren die Tests ohne Shell-
oder Python-Testlogik. Historische absolute Classpath-Pfade sind
Messbelege und werden in einer neuen Umgebung neu gebunden.

# Übertragung auf acht zusätzliche Fälle

24 Ziehungen aus sieben Formelfamilien und einer Rauschkontrolle vergleichen das breite und das erweiterte Profil auf identischen Eingaben. Die beiden Profile lösen dieselben 17 von 21 Ziehungen der sieben Gesetzesfamilien. Beide bleiben bei der Rauschkontrolle bei 0/3. Die auf LLM-SRBench gemessene Verbesserung wiederholt sich in diesem Panel nicht. Auf den ersten fünf Familien erreichte der Ausgangsstand bereits 15/15.

| Fall | Bisheriges breites Profil | Mit Koordinatensuche |
| --- | ---: | ---: |
| Differenzdruck | 3/3 | 3/3 |
| Inverser Wurzelfaktor | 3/3 | 3/3 |
| Euklidischer Abstand | 3/3 | 3/3 |
| Wurzel eines Verhältnisses | 3/3 | 3/3 |
| Rationales Kontrollgesetz | 3/3 | 3/3 |
| Sättigung | 2/3 | 2/3 |
| Quadratische Phase | 0/3 | 0/3 |
| Eingangsabhängigkeit fehlt, Rauschkontrolle | 0/3 | 0/3 |

Der Fit verwendet 256 Punkte, die beiden externen Bereiche je 256. Derselbe gewählte Ausdruck muss an jedem der 512 Punkte innerhalb der vorab festgelegten Toleranz liegen. Das [Protokoll](protocol.md) (Git-Blob `3f4599237501b8d9f0ae8aedcda92fbb51827cef`) nennt die Gesetze und die Prüfschwelle. Es wurde unabhängig von der Implementierung des Suchers festgeschrieben. Nach der Korrektur für kompatible Nullfaktoren wurde das gesamte Panel erneut über Maven ausgeführt. Alle 48 Modellwahlen, Kandidatenzahlen, Fehlerwerte und Bestehensentscheidungen stimmen mit dem ersten Lauf überein. Die [Einzelergebnisse](draws.tsv) enthalten auch Verlierer, Formel, Kandidatenzahl und Laufzeit. Mehrere Ziehungen einer Familie variieren Parameter und Daten.

```sh
mvn -pl regelsuche-discovery-sdk -am test -Dtest=ScientificCoordinateTransferTest \
  -Dsurefire.failIfNoSpecifiedTests=false "-DcoordinateTransferOutput=$PWD/target/coordinate-transfer.tsv"
```

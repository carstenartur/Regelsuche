# Wiederverwendete Arbeitspuffer: vollständiger HQC-Consumer

## Quelle und Änderung

Untersucht wurde `bcgit/bc-java` bei Commit
`156bb51e412b7a2d087282b0fd53c2122a2653ef`. `GF2x.baseMul` legt für jedes
Blatt der bereits vorhandenen Karatsuba-Rekursion ein `long[16]` an. Sandbox
rekonstruiert den privaten Aufrufgraphen und sämtliche Verwendungen des Arrays.
Der generische Regelsuche-Prüfer bestätigt: Zelle 0 bleibt dauerhaft null,
Zellen 1–15 werden bei jedem Helferaufruf vor dem Lesen überschrieben.

Der erzeugte Code legt genau einen Puffer pro äußerem `mul`-Aufruf an und
übergibt ihn durch die unveränderte sequenzielle Rekursion. Ein geteilter
Engine-Zustand oder globaler Pool wird nicht eingeführt. Die transformierte
Quelle durchläuft Java-8-Kompilierung, Quellenreplay und bytegenaues Undo.
Renaming und Negativmutationen prüfen die generische Quellzulassung getrennt.

Der aktuelle Consumer-Test vergleicht 30 Produkte über zehn Größen einschließlich
aller HQC-Parameter mit einer unabhängigen Carryless-Polynomrechnung. Zielalias
mit beiden Eingaben ist enthalten. Kapselung, Entkapselung und implizite
Zurückweisung stimmen für alle drei Parametersätze überein. Ein zusätzlicher
BC-Test prüft 32 parallele Aufrufe derselben GF2x-Instanz mit vier Threads.

## Messung am 10. Dezember 2026

JMH 1.37, Temurin 25.0.5+8, ein Thread, drei unabhängige JVM-Forks je Arm,
je drei Warmup- und fünf Messiterationen von einer Sekunde, Heap 256–512 MiB.
Andere Benchmarks und Builds des Arbeitsteams waren während des Laufs pausiert.
Schlüsselerzeugung, Schlüsselaufbereitung und Klassloader-Einrichtung liegen
außerhalb der Messung. Die gemessenen KEM-Aufrufe enthalten die normalen
Hash-, Kodierungs- und Feldoperationen; bei der Kapselung gehört die gemeinsame
Rückgabezusammenstellung des Harnesses dazu. Such- und Kompilierungsarbeit
wird nicht als Kosten des einzelnen KEM-Aufrufs ausgegeben.

| Aufruf | Parametersatz | Original µs | Arbeitspuffer µs | Zeitmitteländerung | Original B/Aufruf | Arbeitspuffer B/Aufruf | Allokationsänderung |
|---|---:|---:|---:|---:|---:|---:|---:|
| Kapselung | 128 | 804,37 | 724,30 | −9,95 % | 187.919,83 | 118.215,47 | −37,09 % |
| Kapselung | 192 | 2.295,13 | 2.273,78 | −0,93 % | 443.855,66 | 234.189,19 | −47,24 % |
| Kapselung | 256 | 5.052,97 | 4.470,53 | −11,53 % | 1.002.116,68 | 372.543,76 | −62,82 % |
| Entkapselung | 128 | 1.269,35 | 1.143,23 | −9,94 % | 271.425,04 | 166.880,18 | −38,52 % |
| Entkapselung | 192 | 3.522,92 | 3.264,60 | −7,33 % | 634.491,09 | 319.951,31 | −49,57 % |
| Entkapselung | 256 | 7.539,37 | 6.577,64 | −12,76 % | 1.442.989,83 | 498.550,16 | −65,45 % |

Alle sechs Allokationsintervalle sind getrennt. Bei der Zeitmessung gilt das
für Entkapselung 128/256 und Kapselung 256. Für Kapselung 128/192 überlappen die
99,9-%-Intervalle; Entkapselung 192 hat ebenfalls einen kleinen Überlappungsbereich.
Die sechs Mittelwertreduktionen sind daher keine sechs unabhängig aufgelösten
Latenzverbesserungen. Ein Host und eine JVM liefern keine portable Leistungsgrenze.

[Rohdaten einschließlich Fork-Werten](jmh.json.gz) und
[Quell-/Bytecodebeleg](receipt.json) erhalten die genaue Identität. Die letzte
Quelländerung entfernte Einrückung auf einer leeren Zeile. Die neu kompilierten
Original- und Kandidatenklassen sind bytegleich zu den tatsächlich gemessenen
Klassen; beide Quellhashes stehen im Beleg.

## Konsequenz für die Suche

Die große Allokationswirkung entsteht ohne neue Multiplikationsidentität und
ohne Änderung der Karatsuba-Zerlegung. Die Verbindung von Quellbesitz,
nichtüberlappender Nutzung und geprüfter Initialisierung erschließt einen
anderen Suchraum als die reine Minimierung arithmetischer Operationen.
Für MLKEM-/MLDSA-Akkumulatoren reicht dieser Beleg nicht: Dort müssen
Nullinitialisierung, Aliasbeziehungen und die Reihenfolge der Ausgabeschreibzugriffe
gesondert erhalten bleiben. Auch ein BLS-Projektivplan benötigt zusätzlich
einen passenden Speicherplan und eine eigene vollständige Messung.

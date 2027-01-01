# Schwellenwerte schließen die Lücke auf bekannten Eingaben

Auf den 59 Tabellen erreicht der erweiterte Plan innerhalb der Toleranz überall die kleinste mögliche quadratische Abweichung für deterministische Funktionen der gegebenen Eingaben. Sind bei gleicher Eingabe verschiedene Zielwerte vorhanden, minimiert deren Mittelwert die Fehlerquadratsumme. Die Referenzuntergrenze wird nur in der Auswertung berechnet. Die Suche erhält weder diese Grenze noch Referenzmodelle.

| Vergleich gegen den kleinsten RMSE von elf Verfahren | Siege | Gleich | Verluste |
|---|---:|---:|---:|
| [Plan aus #1866](../shared59/README.md) | 1 | 33 | 25 |
| Zusätzlich höchstens acht Blätter | 1 | 33 | 25 |
| Höchstens 32 Blätter | 2 | 38 | 19 |
| Höchstens 1.024 geteilte Operationen für die Zusatzstufe | 5 | 47 | 7 |
| Erweiterte Grenze von 8.192 | 6 | 53 | 0 |

Auf den 25 früheren Verlusten gewinnt die erweiterte Variante bei beaver1, cloth, iris, mcycle und michelson und zieht 20-mal gleich. Gegen die vier expliziten Referenzverfahren ergeben sich über sämtliche Reihen 35 Siege und 24 Gleichstände. Die [Einzelwerte](regions.csv) enthalten Fehler, stärkste Referenz, Untergrenze und Größe des besten erzeugten Baums. Plus bedeutet einen Vorteil für Regelsuche. Die Schwelle für Gleichstand ist wie zuvor 10⁻⁸ der Populationsstandardabweichung des Zielwerts.

## Operation und Sprache

```java
var flow = SearchFlow.parse("""
        search pieces : Search := by
          budget 37000
          limit 8192
          allow add subtract multiply sign
          let zone : Real := split(x0, 3, 10, 20)
          watch zone
          run partition 9000
        """);
var trace = new SearchTrace();
var leaders = trace.run(() -> flow.fit(x, y));
var exact = leaders.bestKnown();
var compact = leaders.simplestWithinAbsolute(allowance);
```

Der [Messplan](PartitionProbe.java) hängt partition an den bisherigen Plan an und enthält keine Vorgabeformel. split(x,t,a,b) ergibt a für x ≤ t und sonst b. Beide Zweige werden ausgewertet und müssen endlich sein. Der Compiler verwendet Addition, Subtraktion, Multiplikation und Vorzeichen. Fehlt eine dieser Operationen in der erlaubten Menge, überspringt die neue Stufe die Erzeugung. Daher wird keine neue Freigabe für eingeschränkte Funktionsmengen vorausgesetzt. limit gilt für explizite Angebote und partition. Ohne Angabe bleiben 1.024 geteilte Operationen zugelassen. Frühere Erzeuger behalten ihre eigenen Schranken. Die Vorhersageauswahl bleibt unverändert.

Der Baum teilt rechteckige Bereiche anhand des jeweils größten Rückgangs der Fehlerquadratsumme. Er prüft Grenzen zwischen verschiedenen Werten jeder Koordinate. Gleiche Eingaben bleiben zusammen. Blätter liefern lokale Mittelwerte. Ein Schnitt ohne unmittelbaren Gewinn kann nachfolgende Wechselwirkungen erschließen. Die Stufe archiviert Zwischenstände bei Zweierpotenzen der Blattzahl, an der Größenkontrolle und am Ende. Die Schranken betragen 36 Ebenen und 8.192 ausgeschriebene Operationen. Jeder Schnitt kostet 15 ausgeschriebene Operationen. Identische Teilbäume werden pro Zeile einmal ausgewertet. Das Protokoll enthält Gewinn, Anzahl der Blätter mit nur einer Beobachtung und Auswertungskosten. Die Größe des Suchraums ist begrenzt, es gibt keine allgemeine Optimalitätsgarantie.

## Wie viel ist Interpolation?

Die Blattgrenzen sind Filter auf den erzeugten Zwischenständen. Bei den 25 aufgeholten Fällen enthalten die besten Bäume 2.753 Blätter, davon 2.378 mit nur einem Messwert. Lässt man nur archivierte Bäume ohne solche Blätter zu, wird eine Niederlage aufgeholt. Bei höchstens so vielen ausgeschriebenen Operationen wie der jeweilige alte Sieger wird keine der 25 aufgeholt. Die [Kontrolle mit Standardlimit](restricted.csv) wiederholt die isolierte neue Stufe mit 1.024 Operationen und kombiniert ihren Fehler mit dem bisherigen Sieger. Sie bestätigt die Bilanz des Archivfilters. Die 45 exportierten Baumsieger lieferten beim erneuten Einlesen auf sämtlichen Zeilen dieselben Vorhersagen.

Bei strikter Wahl des kleinsten Fehlers steigt der Median von 134 auf 435 ausgeschriebene Operationen. 20 der 45 größeren Sieger verbessern den Fehler nur innerhalb der Toleranz. Mit der kürzesten Formel bis zum jeweiligen Minimum plus Berichtstoleranz werden [27 Sieger kleiner](compact.csv), der Median sinkt auf 199 und die Bilanz bleibt 6/53/0. Die optionale absolute Fehlertoleranz wird in Einheiten des Zielwerts angegeben. Die Ergebnisarchive behalten alle bisherigen Siegerausdrücke.

Die [zusätzliche Gruppenprüfung](holdout.csv) hält auf jeder der 25 Reihen fünfmal disjunkte Gruppen identischer Eingaben zurück. Die Gruppenzuordnung wird aus den eindeutigen Eingabevektoren mit Startwert 42 erzeugt. Alle Zeilen werden einmal außerhalb der Anpassung vorhergesagt. Verglichen werden die isolierte neue Stufe, der Trainingsmittelwert und Extra Trees mit 24 Bäumen und Mindestblattgröße eins. Die neue Stufe gewinnt 16-mal gegen den Mittelwert und verliert 25-mal gegen Extra Trees. Die Reihen wurden wegen früherer Niederlagen ausgewählt. Dies ist eine explorative Gegenprobe ohne zeitliche Trennung und kein Test der gesamten Vorhersagepipeline.

## Budget und Wiederholung

Die [59 Tabellen](../series59/manifest) umfassen 6.041 bekannte Zielwerte. Die bisherigen Kontrollläufe und elf Referenzen wurden wiederverwendet. Der neue Java-Lauf enthält sämtliche bisherigen Stufen. Die kooperative Suchfrist liegt bei 37 Prozess-CPU-Sekunden innerhalb einer nachträglich geprüften Obergrenze von 45 Sekunden pro Reihe. Ein Kern, 710 MiB Heap, JDK 25. Die Java-Prozesse benötigten einschließlich Start und Export maximal 15,52 Sekunden zuvor und 16,21 Sekunden jetzt. Insgesamt stieg der Verbrauch von 290,22 auf 384,82 Sekunden. Die elf Vergleichsverfahren zusammen benötigten je Reihe höchstens 20,93 Sekunden ohne Python-Start und Import. Keine Stufe erreichte ihre Frist. Größenkontrolle, Nachrechnung und Gruppenprüfung sind separate Diagnosen und beeinflussen keine Vollanpassung.

Die [Prüfung der 25.408 Archiventscheidungen](details.csv) kontrolliert auch alle 12.134 Übernahmen. Für eine Wiederholung gelten die [Daten- und Klassenpfadangaben](../series59/README.md) mit OLD_CP aus Commit 66cc2ead35b33ae8085789f212c3c1a9c887ee5d und dem hiesigen reproduce.sh. Für die reine Nachrechnung im ausgepackten Messordner die Verzeichnisse architecture-flow und series59 in PYTHONPATH aufnehmen. Dann audit.py, ../series59/models.py und regions.py ausführen. Die Datei restricted.csv enthält die Ergebnisse des separaten Java-Laufs.

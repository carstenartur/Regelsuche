# Barrett-Reduktion aus belegten Quellbereichen

## Vertrag und mathematischer Beleg

Der Kern prüft einen konkreten ganzzahligen Reduktionsplan. Für `p > 1` müssen
`K = bitLength(p)`, `R = 2^(2K)` und `mu = floor(R/p)` gelten. Die belegte
Eingabe liegt vollständig in `0 <= x < 2p²`. Der Plan berechnet
`q = floor(x*mu/R)` und `r = x-q*p`, gefolgt von genau zwei sequenziellen
Korrekturen `if (r >= p) r -= p`.

Mit `delta = R-mu*p` gilt `0 <= delta < p`. Daraus folgt
`0 <= x/p-x*mu/R = x*delta/(pR) < 2p²/R < 2`. Der approximierte Quotient
unterschätzt `floor(x/p)` deshalb um höchstens zwei. Der Zwischenrest liegt
in `[0,3p)`; beide Korrekturen liefern den kanonischen Rest in `[0,p)`.
Der Beleg benötigt weder einen Primzahltest noch einen ungeraden Modulus.
Der unabhängige Prüfer berechnet die Metadaten und die obere Fehlerschranke
erneut. Eine falsche Verschiebung, ein anderer Kehrwert oder eine offene
Eingabeschranke erzeugt keinen Beleg.

## Aufruferbereiche und Quellpflichten

`BarrettReductionSdk.project` leitet den Bereich des tatsächlichen typisierten
Arguments ab. Freie Eingaben besitzen keinen angenommenen Zahlenbereich.
Positive exakte `mod`- und erfolgreiche `modInverse`-Ergebnisse, Literale,
Addition, Subtraktion, Negation und Produkte erlauben eine Intervallauswertung.
Nicht bekannte oder teilweise negative Bereiche bleiben unbewiesen. Die
Zwischenschritte und der unabhängige Kernprüfer teilen Arbeits-, Zeit-, Bit-
und Speichergrenzen; der Kernbeleg ist nur privat konstruierbar.

Ein Wertbereich bei erfolgreicher Auswertung beweist keine Totalität. Ein
Java-Adapter muss Eingabeauswertung, Ausnahmen und andere Effekte erhalten.
Zusätzlich muss er die tatsächlichen Bindungen, beide `>=`-Tests und die
unveränderten Metadaten an den geprüften Plan binden. Weder ein Bibliotheksname
noch ein Quellenhash ersetzt diese Prüfung. Der Baustein allein gewährt keine
Änderungsberechtigung. Montgomery-Reduktionen und ihre Carry-/Radix-Belege
sind ein eigener Vertrag.

## Vergleich und Reproduktion

Die Kernfamilie vergleicht jeden Eingang im angegebenen Bereich für sämtliche
Moduli von 2 bis 97 mit unabhängiger Ganzzahldivision. Das Panel enthält Fälle,
die beide Korrekturen brauchen, und exakte Vielfache, die einen falschen `>`-Test
von `>=` unterscheiden. 127-, 381- und 4096-Bit-Grenzfälle umfassen gerade und
zusammengesetzte Moduli. Die SDK-Familie prüft unbeschränkte, negative und zu
große Argumente sowie jeden Arbeits- und Abbruchpunkt des kombinierten Belegs.
Numerische Unterklassen sind an den Metadatengrenzen unzulässig.
Der gezielte Maven-Lauf vom 10. Dezember 2026 besteht alle zehn Kern-/SDK-Tests.
Der eigenständige Folgelauf auf `main@c8f5ec43` bestand am selben Tag ebenfalls
alle zehn Tests ohne Fehler oder ausgelassene Fälle. Der Offline-Lauf mit
Temurin 25.0.5 und Maven 3.9.16 baute acht Reaktormodule aus diesem Checkout.
Die Compiler-Eingabelisten bestätigen beide neuen Produktions- und beide
Testquellen in den bestehenden `-Xlint:all -Werror`-Prüfungen. Der Slice
benötigt keine Änderungen aus den noch offenen Scratch-, Scalar- oder
Computation-Potenz-PRs. Strategieverweise und Diff-Prüfung bestanden ebenfalls.
Nach Integration der Potenz- und Scratch-PRs wurde derselbe unveränderte
Testgate auf `main@aaadaa29` erneut ausgeführt: zehn erfolgreiche Tests in acht
erfolgreichen Modulen. Die vier Barrett-Produktions-/Testdateien blieben bei
dieser Aktualisierung bytegleich.
Die getrennte Sandbox-Qualifikation erreicht den normalen Value-/Nennerpfad
mit umbenannten `CoupledResidues`-Quellen für die Moduli 43, 45 und 59. Sie
vergleicht kompiliertes Original und erzeugten Code sowie ein unabhängiges
Polynom-/Inversenorakel; Quellenänderungen sperren Apply. Der Satz wird somit
von einer tatsächlichen Java-Quellprojektion verwendet. Die Quellprüfung und
ihre Grenzen sind in Sandbox unter `sandbox_math_cleanup/ARCHITECTURE.md`
beschrieben und bleiben getrennt vom arithmetischen Kernvertrag.

## Offener Beleg für weitere Quellformen

Die neue Projektion gilt für den **ungekürzten 2K-Kernel mit zwei gebundenen
Korrekturen**. Sie ersetzt nicht die separate Legacy-Zulassung des historischen
Bouncy-Castle-`Fp2Element`. Im ausdrücklich verglichenen
[Quellstand 6b4f582](https://github.com/bcgit/bc-java/blob/6b4f58259d2b3ee8301fda1d6c8798f816abc5ea/core/src/main/java/org/bouncycastle/crypto/bls/Fp2Element.java)
berechnet der Kernel zuerst `x >> (K-1)`, multipliziert mit einem Kehrwert für
`BARRETT_BITS = 2K+2`, verschiebt erneut und korrigiert in einer `while`-Schleife.
`reduceSigned` sowie bedingte Additions-, Subtraktions- und Negationshelfer
benutzen weitere Bereichsbedingungen. Die Quellen sind damit strukturell
verschieden; Namensgleichheit würde keinen Beleg übertragen.

Ein allgemeiner Ersatz dieser Legacy-Zulassung benötigt getrennt:

- einen Quotientenfehlerbeleg für **beide** tatsächlichen Abrundungen und die
  breitere Kehrwertskala;
- einen Nachweis von Schleifeninvariante, Terminierung, Korrekturzahl und
  Vorzeichenbehandlung aus den tatsächlichen Bindungen und Zweigen;
- belegte kanonische Aufruferdomänen, einschließlich ihrer Gültigkeit an jedem
  Helper-Aufruf; ein Kommentar über reduzierte Komponenten liefert diese nicht;
- einen Initialisierungs-/Wertbeleg für private, nicht durch einen normalen
  externen Getter erreichbare Metadaten oder zulässige geprüfte Laufzeitguards.

Die vorhandene Hash-Zulassung bleibt deshalb ausdrücklich Legacy. Der neue
generische Kernel ist trotzdem über den gewöhnlichen Analyze-/Nennerpfad
erreichbar. Source-backed Montgomery-Wort-, Carry- und Radixgesetze bleiben
eine weitere, davon getrennte offene Aufgabe. Keiner dieser offenen Belege
wird durch den aktuellen Satz oder das allgemeine Mathematik-Opt-in ersetzt.

```bash
mvn -pl regelsuche-optimization-sdk -am test \
  -Dtest=BarrettReductionTest,BarrettReductionSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

Dieser Vergleich belegt Werte und Ablehnungsgrenzen. Er misst keine
Laufzeitverbesserung und rechtfertigt keinen neuen Standard-Optimierungspfad.

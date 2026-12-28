# Untergrenzen für den Durchmesser zulässiger Tupel mit Rangbedingungen und gekoppelten Randblöcken

*Regelsuche · Forschungsnotiz 3 · Rechnerischer Preprint zur Begutachtung · 28. Dezember 2026*

## Zusammenfassung

Sei $H(k)$ der kleinste Durchmesser einer zulässigen Menge aus $k$ verschiedenen ganzen Zahlen. Aus veröffentlichten Untergrenzen für kleinere Mengen leiten wir $H(632)\ge4278$ und $H(1000)\ge6818$ ab. Bei 632 schließen wir die Gleichheit in einer bekannten additiven Schranke aus, weil zwei disjunkte optimale Blöcke von je 248 Punkten dieselben Restklassen auslassen müssen. Bei 1000 schreiben wir untere Rangschranken in einem Primzahlsieb fort. Hinzu kommen 55 Verbesserungen zwischen 344 und 400 gegenüber einer festgelegten Referenztabelle. Ein Vergleichssieb bis 13 erreicht 40 dieser 55 Werte. Lean prüft alle 57 relativen Schranken und verwendet bei 632 ein eigenständiges Rangargument.

## 1. Definitionen, Voraussetzungen und Vergleich

Eine Menge $X$ ganzer Zahlen ist zulässig, wenn sie modulo jeder Primzahl $p$ mindestens eine Klasse auslässt. Ihr Durchmesser ist $\max X-\min X$. Wir verschieben eine mögliche Lösung zu $0=x_0<x_1<\cdots<x_{k-1}$. Da modulo 2 eine Klasse frei bleibt, sind alle Einträge gerade. Jede Teilmenge ist wiederum zulässig.

Sei $B_j$ eine übernommene Untergrenze für $H(j)$. Dann gilt

$$
x_{i+j-1}\ge x_i+B_j \qquad(0\le i\le k-j). \tag{1}
$$

Wir verwenden die tabellierten Durchmesser bis 342 [1,2] ausschließlich als Untergrenzen sowie die veröffentlichten Abschätzungen für 343, 370 und 385 [3,4]. Besonders wichtig sind die folgenden Werte.

| $j$ | 248 | 338 | 341 | 342 | 343 | 370 | 385 |
|---|---:|---:|---:|---:|---:|---:|---:|
| $B_j$ | 1620 | 2298 | 2322 | 2328 | 2334 | 2530 | 2656 |

Die historischen Ausschlussrechnungen hinter den Eingangsgrößen werden hier nicht wiederholt. Jeder Nachweis benennt seine Eingaben. Keine neue Ergebniszeile setzt eine andere neue Zeile voraus.

**Satz 1 unter den angegebenen Voraussetzungen.** Es gelten die Schranken in Anhang A sowie die beiden Untergrenzen der letzten Spalte.

| $k$ | Untergrenze [4] | Obergrenze [1] | Neue Untergrenze |
|---:|---:|---:|---:|
| 632 | 4276 | 4680 | **4278** |
| 1000 | 6810 | 7802 | **6818** |

Der festgehaltene Stand von [1] enthält 404 Größen. Je Größe vergleichen wir die stärkste verzeichnete Untergrenze und die stärkste Obergrenze getrennt. Bei 57 der 63 Größen mit verschiedenen Grenzen steigt die Untergrenze. Unverändert bleiben 343, 370, 385, 1783, 2000 und 5000. Die Obergrenzen bleiben bestehen.

**Vorarbeiten.** In den Polymath-Diskussionen von 2013 finden sich Partitionsschranken durch dynamische Programmierung [3,5]. Abschnitt 3.9.2 von Polymath8a [4] kombiniert ein Vorsieb mit der Minimierung über geordnete Partitionen und nennt beide Vergleichswerte aus Satz 1. Wir formulieren diese Idee mit Rängen. Die Verbesserungen gegenüber [1] begründen keinen Prioritätsanspruch für die Methode.

## 2. Fortschreibung und Zertifikate

Bei fest gewählten ausgelassenen Klassen enthalte $S$ die noch verfügbaren Positionen im Fenster $[0,D]$. Wir bezeichnen das kleinste Element von $S$ ab $t$ mit $N_S(t)$ und setzen es bei leerer Auswahl auf $+\infty$. Wir verlangen $0\in S$. Unter Einschluss von $B_2=2$ setzen wir $y_0=0$ und berechnen

$$
y_i=N_S\left(\max_{\substack{2\le j\le i+1\\j\text{ verwendet}}}
                    (y_{i-j+1}+B_j)\right). \tag{2}
$$

**Lemma 2.** Für jede Belegung in $S$, die (1) erfüllt, gilt $x_i\ge y_i$ bei jedem Rang.

**Beweis.** Bei null gilt die Behauptung. Bei jedem weiteren Rang liefern (1) und die früheren Ungleichungen mindestens das angegebene Maximum. Da $x_i$ verfügbar ist, liegt es mindestens an der ersten verfügbaren Position ab dieser Schwelle. $\square$

Passt ein Rang nicht mehr ins Fenster, darf die Rechnung abbrechen. Weitere Ausschlüsse verkleinern die Auswahl. Für das Produkt $W$ aufeinanderfolgender Primzahlen ab 2 stellt der chinesische Restsatz eine ausgelassene Klasse je Primzahl durch eine Verschiebung $a$ dar. Im Fenster ist $S=\{t:\gcd(a+t,W)=1\}$. Wegen des Nullpunkts gilt $\gcd(a,W)=1$. Beim Hinzufügen von $p$ prüfen wir alle Fortsetzungen $a+cW$ mit $0\le c<p$ außer der durch $p$ teilbaren. Mehrere freie Klassen können zu Doppelzählungen führen, aber keine Lösung geht verloren.

**Kurze Zertifikate.** Zum Widerspruch genügt je benutztem Rang ein Vorgänger. Bei einem Sprung $s$ addieren wir $B_{s+1}$ und rücken zur nächsten verfügbaren Position vor. Die Induktion aus Lemma 2 gilt entlang dieses Weges auch ohne Maximierung. Ein innerer Knoten wählt eine Primzahl und hat je möglicher ausgelassener Klasse außer null ein Kind. Schließen alle Kinder den Durchmesser aus, so auch der Elternknoten. Die Nullklasse ist durch den Ursprung belegt.

[RankBounds.lean](../lean/RankBounds.lean) beweist diese Regel für beliebige Pfaddaten. Jedes Blatt prüft, dass alle Ränge unter $k$ bleiben und die letzte Untergrenze $D+2$ erreicht. Der begrenzte Vorschub kann früh enden und die Schranke damit nur abschwächen. Die Erzeugung der Zertifikate und die Wahl der Verzweigungsprimzahl sind für die Korrektheit unerheblich. Ein offener Zweig lässt die Prüfung scheitern. Die Lean-Voraussetzung `Placement` umfasst (1), Normierung, Parität und ausgelassene Klassen der aufgeführten Primzahlen. Sie folgt aus Zulässigkeit und den übernommenen Schranken.

## 3. Zwei optimale Blöcke bei 632

Die bekannte Zerlegung [4] nutzt $248+385-1=632$ und $1620+2656=4276$. Angenommen, eine Lösung passt in $[0,4276]$. Wir wenden (1) auf einen Block von 248 und einen direkt anschließenden Block von 385 Punkten mit gemeinsamem Endpunkt an und vertauschen dann die Größen. Beide Ungleichungen jeder Zerlegung müssen Gleichheiten sein. Daher gilt

$$
x_0=0,\qquad x_{247}=1620,\qquad x_{384}=2656,\qquad x_{631}=4276. \tag{3}
$$

In halben Einheiten $z_i=x_i/2$ liegen jeweils genau 248 Punkte in $[0,810]$ und $[1328,2138]$. Für jede ungerade Primzahl müssen beide Blöcke eine gemeinsame freie Klasse besitzen. Halbieren erhält bei ungeradem Modul die Existenz einer solchen Klasse.

### 3.1. Erstes Sieb

Wir wenden (2) in ursprünglichen Einheiten auf das ganze Fenster an, mit allen Eingaben bis 343 sowie 370 und 385. Die Spiegelung $x\mapsto4276-x$ ersetzt $a$ durch $-4276-a\bmod W$. Auch die Spiegelung einer Lösung erfüllt alle Bedingungen. Nach 17 genügt deshalb bei echten Lösungen der kleinere Vertreter jedes Spiegelpaars. Diese Reduktion nutzt den erzwungenen Endpunkt aus (3).

| Primzahl | Fortsetzungen | Verbleibend vor möglicher Spiegelung |
|---:|---:|---:|
| 3 | 2 | 1 |
| 5 | 4 | 3 |
| 7 | 18 | 10 |
| 11 | 100 | 52 |
| 13 | 624 | 208 |
| 17 | 3328 | 994 |
| 19 | 8946 | 2494 |

Der Schritt bei 19 beginnt mit 497 Vertretern. Die 2494 resultierenden Verschiebungen modulo 9699690 ergeben die Summe 11721714292.

### 3.2. Gemeinsame freie Klassen und Randbedingungen

Für jede Verschiebung ist die halbe Position $t$ verfügbar, falls $\gcd(a+2t,9699690)=1$. Ab jetzt betrachten wir nur die beiden Randblöcke. Für die nächste Primzahl $p$ verzweigen wir über die gemeinsam ausgelassene Klasse $r$. Eine Wahl scheidet aus, wenn sie einen erzwungenen Punkt entfernt oder einem Block weniger als 248 Positionen lässt. Das Weglassen der mittleren Punkte schwächt die Bedingungen nur ab.

Von jedem der vier Blockenden aus sei $d_i$ der Abstand der $i$-ten verfügbaren Position nach innen mit $d_0=0$. Der $i$-te gewählte Punkt muss Platz für $248-i$ Punkte einschließlich seiner selbst und des anderen Endpunkts lassen. Deshalb gilt

$$
d_i\le M_i=810-B_{248-i}/2. \tag{4}
$$

Das Programm prüft $1\le i\le16$. Bei $d_i>M_{i-1}$ sind die ersten $i$ verfügbaren Positionen unverzichtbar. Entfernte man eine davon, rückte der gewählte Rang $i-1$ mindestens bis $d_i$ vor. Es ist also zulässig, auch nur die Position bei $d_{i-1}$ als erzwungen zu markieren. Durch Spiegelung gilt die Prüfung ebenso vom rechten Rand aus.

Die Zähler beziehen sich auf die Zustände nach der angegebenen Primzahl und der Randprüfung vor der nächsten Verzweigung.

| Letzte Primzahl | Zustände |
|---:|---:|
| 19 | 2494 |
| 23 | 37106 |
| 29 | 703180 |
| 31 | 7536119 |
| 37 | 672416 |
| 41 | 337 |
| 43 | 1 |
| 47 | 0 |

Die zweite Stufe besucht einschließlich der Fehlschläge 10 176 696 Knoten. Der einzige Zustand nach 43 hat $a=4277461$ und die ausgelassenen Halbklassen $(10,8,8,19,5,4)$ für $(23,29,31,37,41,43)$. Jeder Block hat noch 249 mögliche Positionen. Jede Klasse modulo 47 kommt im ersten mindestens dreimal und im zweiten mindestens zweimal vor. Jede Auslassung hinterlässt weniger als 248 Positionen. Dieser Widerspruch und die Parität ergeben $H(632)\ge4278$.

Das [zweistufige Programm](../blocks.js) protokolliert die Verschiebung, die sechs Halbklassen, beide Blockgrößen und die beiden minimalen Klassenhäufigkeiten modulo 47. Es bricht bei Abweichung von den elf Werten ab. Das [Protokoll](../blocks.txt) erlaubt den Vergleich mit einer unabhängigen Umsetzung.

### 3.3. Eigenständiger Lean-Beweis aus beiden Rangrichtungen

Der vorige Nachweis bestimmt die bis 43 verbleibende Konfiguration. Für einen zweiten Beweis können wir auf diese Klassifikation verzichten. Alle Positionen einschließlich der Mitte bleiben im Spiel. Wir rechnen hier in halben Einheiten mit $D=2138$.

Für die Rangdifferenz $s$ sei $C_s$ die Summe der Eingangsgrenzen einer gewählten Zerlegung in Sprünge. Ein Sprung $j$ trägt $B_{j+1}/2$ bei. Durch wiederholtes Anwenden von (1) folgt

$$
z_{i+s}\ge z_i+C_s .
$$

Ausgehend von $C_0=0$ gibt eine Tabelle für jedes positive $s$ einen Schnitt $j$ an. Lean prüft $0<j\le s$ und $C_s\le C_{s-j}+B_{j+1}/2$. Die Zerlegungen müssen die Summe nicht maximieren.

Die bisher ausgelassenen Klassen sperren die Menge $M$. Wir bilden für Rang $i$ das Maximum aus $C_i$, der vorigen Schranke plus eins für $i>0$ und $L_j+C_{i-j}$ für ausgewählte Vorgänger $j<i$. Der Vorschub zur ersten Position außerhalb von $M$ ergibt $L_i$. Auch ein vorzeitiges Ende des begrenzten Vorschubs erhält die Gültigkeit. Bei $L_i+C_{631-i}>D$ ist der Zweig unmöglich.

Die Rechnung für die gespiegelten Positionen $D-z_{631-i}$ mit gespiegelter Sperrmenge ergibt $R_i$. Zusammen gilt

$$
L_i \le z_i \le D-R_{631-i}.
$$

Insbesondere erzwingt $L_i+R_{631-i}=D$ die Position $L_i$. Die auszulassende Klasse einer weiteren Primzahl $p$ darf keine erzwungene Position enthalten. Sind alle Klassen belegt, scheidet der Zweig aus. Andernfalls prüfen wir jede noch mögliche freie Klasse. Die erzwungenen Reste dürfen die Reihenfolge der Primzahlen bestimmen. Unzureichende Rekursionstiefe oder ein widerspruchsfreier Zweig ohne weitere Primzahl führen zum Scheitern des Nachweises.

Die Korrektheit folgt durch Induktion über die verbleibende Tiefe. In einem hypothetischen zulässigen Tupel gibt es eine freie Klasse für die gewählte Primzahl. Sie übersteht die Prüfung der erzwungenen Positionen, und ihr Ausschluss erhält jeden Tupelpunkt. Das zugehörige Kind könnte daher nicht ausgeschlossen worden sein. Zu Beginn ist die Sperrmenge leer. Die vollständige endliche Rechnung liefert den Widerspruch.

Die [Lean-Suche](../lean/Sieve632.lean) nutzt 1576 zusätzliche Vorgängerpaare. Der [Normierungsbeweis](../lean/Bridge632.lean) zeigt Parität, Erhaltung freier Klassen und die Schranken für aufeinanderfolgende Teiltupel. Der [abschließende Satz](../lean/Blocks632.lean) verbindet diese Ergebnisse. Seine Voraussetzung `Historical` betrifft die positiven Einträge der Eingabetabelle für Größen bis 385. Die frühere Voraussetzung `Classification` entfällt. Die [JavaScript-Kontrolle](../audit632.js) rekonstruiert die Tabellen und besucht 644 947 Knoten, darunter 132 905 mit mindestens einem Kind. Ihre Zähler gehen nicht in den Beweis ein.

## 4. Fortschreibung bis 1000 Punkte

Für $k=1000$ setzen wir $D=6816$ und verwenden die 68 in [wheel.js](../wheel.js) aufgeführten Werte aus Abschnitt 1. Diese reduzierte Auswahl erleichtert eine getrennte Wiederholung. Weggelassene Ungleichungen können (2) nur abschwächen.

| Primzahl | Fortsetzungen | Erfüllen (2) |
|---:|---:|---:|
| 3 | 2 | 2 |
| 5 | 8 | 8 |
| 7 | 48 | 37 |
| 11 | 370 | 134 |
| 13 | 1608 | 243 |
| 17 | 3888 | 352 |
| 19 | 6336 | 262 |
| 23 | 5764 | 46 |
| 29 | 1288 | 0 |

Alle $46\cdot28$ Fortsetzungen des letzten Schritts scheitern. Nach Lemma 2 existiert keine solche Lösung. Also gilt $H(1000)\ge6818$. Das Lean-Zertifikat verzweigt direkt über Klassen und benötigt keine großen Verschiebungen. Seine 12 376 gespeicherten Zeilen nutzen gemeinsame Teilbeweise mehrfach.

## 5. Die 55 kleineren Fälle

Die [Randrechnung](../bounds.js) verwendet neben dem geraden Abstand nur die sechs Eingaben $j=338,341,342,343,370,385$, soweit $j\le k$. Seien $L_i$ und $R_i$ die bei null beginnend gezählten Abstände verfügbarer Positionen vom linken bzw. rechten Rand von $[0,D]$. Der rechte Fensterrand muss nicht belegt sein. Für $i+t=k-j$ verlangt (1)

$$
L_i+R_t\le D-B_j. \tag{5}
$$

Es gilt nämlich $x_i\ge L_i$ und $x_{k-1-t}\le D-R_t$. Der dazwischenliegende Block enthält einschließlich der Endpunkte $j$ Punkte. Je Seite genügen die ersten $k-338+1$ Positionen. Sind die notwendigen Bedingungen erfüllt, wählt das Programm eine Primzahl, für die die betrachteten Positionen zusammen alle Klassen treffen. Es verzweigt über jede mögliche ausgelassene Klasse außer null und prüft erneut (5). Findet es keine solche Primzahl, bleibt der Zweig offen. Für jede Zeile aus Anhang A schließt die Rechnung das ganze Fenster bis zwei unter der behaupteten geraden Schranke aus. Die unabhängigen Lean-Pfade verwenden direkt (1).

**Beispiel mit einer Eingabe.** Für $k=400$, $D=2728$ genügt $B_{385}=2656$. Die beiden Randfenster der Breite 72 müssen je 16 Punkte liefern und $L_i+R_{15-i}\le72$ erfüllen. Die folgende unabhängige Rechnung prüft alle 480 zu 2310 teilerfremden Verschiebungen.

```python
from math import gcd

counts = [0, 0, 0, 0]
for a in range(2310):
    if gcd(a, 2310) != 1:
        continue
    L = [t for t in range(73) if gcd(a+t, 2310) == 1]
    R = [t for t in range(73) if gcd(a+2728-t, 2310) == 1]
    if len(L) < 16:
        counts[0] += 1
    elif len(R) < 16:
        counts[1] += 1
    elif any(L[i] + R[15-i] > 72 for i in range(16)):
        counts[2] += 1
    else:
        counts[3] += 1
assert counts == [176, 222, 82, 0]
```

Jede Verschiebung scheitert. Daher gilt $H(400)\ge2730$. Ein größerer Durchmesser, der diesen Test besteht, liefert noch kein zulässiges Tupel.

## 6. Was leistet das frühere Verfahren?

Die einfache Zerlegung $H(k)\ge H(343)+H(k-342)$ verbessert 15 Einträge aus [1]. Nur bei 344 und 345 erreicht sie den vollen Wert aus Anhang A. Für einen systematischeren Vergleich berechnen wir (2) für alle teilerfremden Verschiebungen bei sechs festen Primzahlprodukten und nehmen je Größe das Minimum der Endpositionen. Jeder Lauf nutzt alle historischen Eingaben aus Abschnitt 1 ohne Übernahme verbesserter Werte anderer Größen. Die Tabelle gibt unsere Umsetzung der früheren Partitionsidee wieder. Über die von den Autoren 2013 tatsächlich tabellierten Werte sagt sie nichts aus.

| Größte Siebprimzahl | Verbessert zu [1] | Wie Anhang A | Unter Anhang A |
|---:|---:|---:|---:|
| 2 | 15 | 2 | 53 |
| 3 | 40 | 6 | 49 |
| 5 | 53 | 20 | 35 |
| 7 | 55 | 26 | 29 |
| 11 | 55 | 32 | 23 |
| 13 | 55 | 40 | 15 |

Für $k=364$ stehen 2422 in der Referenztabelle, 2424 aus der Zerlegung, 2428 bis 7, 2436 bis 13 und 2442 hier. Unter den 15 Zeilen oberhalb des letzten Vergleichs hat $k=367$ mit 10 den größten Zusatzgewinn. Größere feste Siebe könnten weitere Ergebnisse erreichen. Weder der Vergleich noch die raschere Prüfung eines Zertifikats beweisen einen Laufzeitvorteil der Suche. Der Beitrag besteht in den endlichen Verbesserungen mit nachvollziehbaren Voraussetzungen und reproduzierbarer Prüfung.

## Anhang A. Kleinere Untergrenzen

Die Spalten bis 7 und 13 stammen aus Abschnitt 6. Der Gewinn bezieht sich auf [1]. Alle Differenzen betreffen Untergrenzen. Die Eingaben 370 und 385 fehlen absichtlich.

| $k$ | [1] | Bis 7 | Bis 13 | Hier | Gewinn |
|---:|---:|---:|---:|---:|---:|
| 344 | 2334 | 2336 | 2336 | 2336 | 2 |
| 345 | 2336 | 2340 | 2340 | 2340 | 4 |
| 346 | 2340 | 2344 | 2344 | 2344 | 4 |
| 347 | 2344 | 2350 | 2350 | 2350 | 6 |
| 348 | 2348 | 2354 | 2354 | 2354 | 6 |
| 349 | 2354 | 2358 | 2358 | 2358 | 4 |
| 350 | 2358 | 2364 | 2364 | 2364 | 6 |
| 351 | 2360 | 2366 | 2366 | 2366 | 6 |
| 352 | 2364 | 2370 | 2370 | 2372 | 8 |
| 353 | 2370 | 2376 | 2376 | 2376 | 6 |
| 354 | 2376 | 2380 | 2382 | 2382 | 6 |
| 355 | 2378 | 2386 | 2388 | 2390 | 12 |
| 356 | 2384 | 2390 | 2390 | 2394 | 10 |
| 357 | 2388 | 2396 | 2396 | 2400 | 12 |
| 358 | 2394 | 2400 | 2402 | 2402 | 8 |
| 359 | 2398 | 2402 | 2406 | 2410 | 12 |
| 360 | 2404 | 2406 | 2414 | 2418 | 14 |
| 361 | 2408 | 2414 | 2420 | 2424 | 16 |
| 362 | 2412 | 2418 | 2426 | 2430 | 18 |
| 363 | 2418 | 2424 | 2430 | 2436 | 18 |
| 364 | 2422 | 2428 | 2436 | 2442 | 20 |
| 365 | 2432 | 2434 | 2442 | 2448 | 16 |
| 366 | 2438 | 2440 | 2448 | 2454 | 16 |
| 367 | 2442 | 2444 | 2450 | 2460 | 18 |
| 368 | 2448 | 2450 | 2456 | 2462 | 14 |
| 369 | 2454 | 2456 | 2462 | 2468 | 14 |
| 371 | 2532 | 2534 | 2534 | 2534 | 2 |
| 372 | 2536 | 2538 | 2538 | 2538 | 2 |
| 373 | 2538 | 2544 | 2544 | 2544 | 6 |
| 374 | 2542 | 2546 | 2546 | 2546 | 4 |
| 375 | 2546 | 2550 | 2550 | 2550 | 4 |
| 376 | 2550 | 2554 | 2554 | 2554 | 4 |
| 377 | 2556 | 2560 | 2560 | 2560 | 4 |
| 378 | 2560 | 2564 | 2564 | 2564 | 4 |
| 379 | 2562 | 2568 | 2570 | 2570 | 8 |
| 380 | 2566 | 2574 | 2576 | 2576 | 10 |
| 381 | 2572 | 2576 | 2580 | 2580 | 8 |
| 382 | 2578 | 2580 | 2582 | 2582 | 4 |
| 383 | 2580 | 2586 | 2590 | 2590 | 10 |
| 384 | 2586 | 2590 | 2596 | 2596 | 10 |
| 386 | 2658 | 2660 | 2660 | 2660 | 2 |
| 387 | 2662 | 2664 | 2664 | 2664 | 2 |
| 388 | 2664 | 2670 | 2670 | 2670 | 6 |
| 389 | 2668 | 2672 | 2672 | 2672 | 4 |
| 390 | 2672 | 2676 | 2676 | 2676 | 4 |
| 391 | 2676 | 2680 | 2680 | 2680 | 4 |
| 392 | 2682 | 2686 | 2686 | 2686 | 4 |
| 393 | 2686 | 2690 | 2690 | 2690 | 4 |
| 394 | 2688 | 2696 | 2696 | 2696 | 8 |
| 395 | 2692 | 2700 | 2702 | 2702 | 10 |
| 396 | 2698 | 2702 | 2708 | 2708 | 10 |
| 397 | 2704 | 2706 | 2714 | 2714 | 10 |
| 398 | 2706 | 2708 | 2720 | 2720 | 14 |
| 399 | 2712 | 2718 | 2724 | 2724 | 12 |
| 400 | 2716 | 2720 | 2730 | 2730 | 14 |

## Anhang B. Reproduktion

Im Verzeichnis der [Vergleichstabelle](../comparison.csv) mit Node.js und Lean 4.33.1 ausführen.

```sh
node bounds.js | diff -u bounds.csv -
node wheel.js | diff -u wheel.csv -
node blocks.js | diff -u blocks.txt -
node papers/controls.js | diff -u papers/controls.txt -
node papers/audit-ranks.js
lean lean/RankBounds.lean
node audit632.js | diff -u audit632.txt -
bash lean/verify632.sh
```

Die Skripte benötigen keine zusätzlichen Pakete. Die ersten drei berechnen die Ausschlüsse neu. Das vierte enthält die Kontrollversuche mit einer Kopie der historischen Eingaben. Ein [separater Prüfer](audit-ranks.js) liest die konkreten Lean-Pfade und gleicht sie mit der Referenztabelle ab. Er besucht 63 260 Knoten in 56 Rangbeweisen. Die Lean-Dateien verwenden die Standardbibliothek und lokale Module. Das [Bauskript](../lean/verify632.sh) kompiliert das Sieb unter Linux mit der passenden Lean-Toolchain. Der allgemeine Rangprüfer ist induktiv bewiesen. Die konkreten Berechnungen verwenden `native_decide` und vertrauen Compiler und Laufzeit. Für 632 leitet Lean (1) aus den historischen Untergrenzen her. In den übrigen Zeilen ist (1) Teil der Eingabevoraussetzung. Aus dem Ausschluss endlicher Durchmesser folgt keine verbesserte Obergrenze für Primzahllücken.

## Literatur

1. Daniel Munro and contributors, [*Leaps in Bounds*, admissible-tuple table](https://github.com/daniel-munro/leaps-in-bounds/blob/9b6329b065f8f9fc5c07102e69d3ef0b98719c5e/literature/bounds/admissible-tuple.csv), Stand `9b6329b`. Einzelwerte für [632](https://leapsinbounds.org/constants/admissible-tuple-632/) und [1000](https://leapsinbounds.org/constants/admissible-tuple-1000/).
2. OEIS Foundation, [A008407](https://oeis.org/A008407), Durchmesser schmaler zulässiger Tupel. Historische Berechnungen von Thomas J. Engelsma und Vorgängern.
3. Andrew V. Sutherland, [*The quest for narrow admissible tuples*](https://sbseminar.wordpress.com/2013/07/02/the-quest-for-narrow-admissible-tuples/), 2013. Diskussion zu 343, 370 und 385.
4. D. H. J. Polymath, [*New equidistribution estimates of Zhang type, and bounded gaps between primes*](https://arxiv.org/html/1402.0811v1), arXiv 1402.0811v1, Abschnitt 3.9.2, insbesondere (3.6), (3.7) und die Beispiele für 632 und 1000 in Version 1.
5. [*More narrow admissible sets*](https://sbseminar.wordpress.com/2013/06/05/more-narrow-admissible-sets/), 2013, Diskussion zur dynamischen Programmierung mit Avishay Tal und anderen.

*Transparenzhinweis.* Suche, Berechnungen, Formalisierung und Text entstanden mit erheblicher KI-Unterstützung. Eine unabhängige fachliche Begutachtung steht aus.

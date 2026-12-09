# Unabhängige Quellenprojektion über orientierte Halbkammern

Sei $m$ die Zahl der Zeilen und $q=n-2$. In der Integraldarstellung für den
kleinsten und größten Rang liegt jedes Paar in $0\le x_i\le y_i\le1$ und trägt
das Gewicht $(y_i-x_i)^q$. Die beiden Faktoren für die Reihenfolge der Minima
und der Maxima werden jeweils als Pfaffian von Paarvorzeichen entwickelt.
Für ungerades $m$ hat die zusätzliche Spalte Einsen. Eine Quelleinheit der
so normierten Summe entspricht dem Zählwert nach Multiplikation mit
$(mn)!/[m!(q!)^m]$.

Der [Halbkammerprüfer](ordinary_chambers.py) ersetzt jeden reellen
Paarvergleich $\operatorname{sgn}(b-a)$ durch
$\mathbf 1_{a<b}-\mathbf 1_{b<a}$. Jede entstehende gewöhnliche Kammer
hat nur zwei Kantentypen: Gewichtskanten $x_i y_i$ und gerichtete
Vergleichskanten $a\to b$. Jede Koordinate ist an höchstens zwei Kanten
beteiligt. Die Komponenten sind daher Wege oder Kreise. Bei der Einschränkung
auf eine Randfläche dürfen mehrere ursprüngliche Koordinaten zu einem freien
Knoten kontrahiert sein. Als Maß verwenden wir dort das Produkt der Differentiale
der noch freien Knoten.

## Divergenz und Ränder

Ein fixierter unterer Knoten hat Wert null, ein fixierter oberer Knoten Wert
eins. Der jeweils andere Wert würde eine Gewichtskante zum Verschwinden
zwingen und trägt für $q>0$ nichts bei. Fixierte Knoten trennen die
Integration. Ein bereits fixierter Endpunkt eines Vergleichs entscheidet
die betreffende Ungleichung. Eine Gewichtskante von null zu eins wird als
$J_1(q)=1$ in der Partitionsliste behalten.

Man betrachte zunächst nur die Gewichtskanten. Eine zusammenhängende
Komponente mit zwei verschiedenen Ankern ist ein Weg ungerader Länge:
Die Typen seiner Knoten alternieren und jeder innere Knoten ist bereits an
zwei Gewichtskanten beteiligt. Somit kann kein offener Paarvergleich an
einen solchen Knoten koppeln. Die ganze Komponente liefert das
abwechselnde Pfadintegral $J_k(q)$. Die Spiegelung $z\mapsto1-z$ und
Wegumkehr erlauben dieselbe Normierung für beide Richtungen.

Auf allen übrigen Gewichtskomponenten $C$ dilatiert der Prüfer die freien
Knoten mit $V_z=z-c_C$. Der gemeinsame Mittelpunkt $c_C$ ist der Wert
eines vorhandenen Ankers, andernfalls null. Mit $D$ freien Knoten,
$E$ Gewichtskanten und dem Gewicht $W^q$ ergibt die Homogenität

$$
\operatorname{div}(V W^q)=(D+Eq)W^q.
$$

Der auswärts gerichtete Fluss bei einem unteren Knoten $z=0$ beträgt $c_C$,
bei einem oberen Knoten $z=1$ beträgt er $1-c_C$. Auf der Grenze $a=b$
eines Vergleichs $a\to b$ erhält man $V_a-V_b=c_{C(b)}-c_{C(a)}$. Der
Faktor $\sqrt2$ der Diagonalfläche kürzt sich mit der Normierung des
Normalenvektors. Der Prüfer kontrahiert diese Grenze zu einem Knoten und
entfernt die erledigte Ungleichung. Jede Rekursion verringert die Zahl
der freien Knoten. Die Gewichte aller Randbeiträge bleiben ganzzahlige
Konstanten. Diese Reduktion gilt für jedes reelle $q>0$; dort ist die
Ableitung der Kantengewichte lokal integrierbar. Bei $q=0$ folgt die
Formel durch stetigen Grenzübergang. Jeder Nenner $D+Eq$ hat in einem
tatsächlich ausgeführten Reduktionsschritt $D>0$.

## Paarorientierung und Kontrolle

Durch gemeinsame Umbenennung der Zeilen kann das erste Matching kanonisch
gewählt werden. Im Produkt der beiden Pfaffiane heben sich die Vorzeichen der
gemeinsamen Permutation auf. Für das zweite Matching wird jede Orientierung
weiter einzeln gezählt. In einem geraden Vergleichszyklus verfolgt das
Programm abwechselnd die Paarung auf der unteren und der oberen Seite. Wird
ein Vergleich entgegen seiner ursprünglichen Orientierung durchlaufen,
wechselt sein Vorzeichen. Bei ungerader Höhe ergibt der Zyklus mit dem
Hilfsindex einen offenen Pfad. Seine beiden Hilfskanten haben Wert eins.
Gleiche Komponentengrößen können nach dieser Vorzeichenrechnung zusammengefasst
werden. Bei acht Zeilen sind die fünf Multiplizitäten für einen festen ersten
Matchingpartner $1,-12,32,12,-48$ für die Typen $(2,2,2,2),(2,2,4),(2,6),
(4,4),(8)$. Hinzu kommt der gemeinsame Faktor 105 für die Wahl des ersten
Matchings.

Der Prüfer vergleicht jeden resultierenden Koeffizienten mit der
[zweiten symbolischen Quellenprojektion](strip_source_projection.py) als
rationale Funktion in $q$. Beim Prüfen des gespeicherten Operators setzt
[die direkte Faktorbildung](chamber_ore_operator.py) den Breitenparameter
$n=q+2$ ein. Sie eliminiert die größten Pfadkomponenten zuerst und bildet
den primitiven polynomialen Operator aus den rationalen Linearfaktoren.
Sämtliche Ergebnisse lassen sich aus den Quellintegralen ohne numerische
Anpassung erzeugen.

```sh
python3 -I ordinary_chambers.py 8
python3 -I ordinary_chambers.py 9
```

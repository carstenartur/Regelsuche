# Berechnete kleine Binärkörper

`BinaryFieldSdk.prepare(modulus, limits, cancellation)` liefert ausschließlich
einen vollständig geprüften Plan. Das monische Reduktionspolynom trägt sein
höchstes Bit mit; die zugelassene Gradgrenze ist zwei bis acht. Die Quelle muss
die gleiche Polynombasis verwenden. Ein gleich großer abstrakter Körper mit
anderer Kodierung genügt nicht.

## Getrennte Erzeugung und Prüfung

Die Erzeugung berechnet Quadratspalten durch Polynomdivision und schlägt eine
Fensterkette der Breite zwei für `2^degree - 2` vor. Die Prüfung kontrolliert
alle möglichen Faktoren bis zum halben Grad. Sie vergleicht die vorgeschlagene
lineare Quadratabbildung für **jeden** Feldwert mit einer separat aufgebauten
Polynomfaltung. Der bestehende Exponentenprüfer rekonstruiert anschließend
jeden Kettenschritt. Weder ein Methodenname noch ein beobachteter Zeitgewinn
kann diesen Beleg ersetzen.

Die Auswertung maskiert beide Multiplikationsoperanden auf die Feldbreite.
Alle Tabellenzugriffe in der Quadratabbildung hängen allein von der öffentlichen
Bitposition ab. Die sieben Quadrate und vier Produkte des Byte-Inversenplans
haben einen festen Ablauf und bilden null auf null ab. Der Plan garantiert
keine bestimmte Maschineninstruktion oder Laufzeit auf einer JVM.

## Ausführbare Kontrollen

```sh
mvn -pl regelsuche-optimization-sdk -am \
  -Dtest=BinaryFieldArithmeticTest,BinaryFieldSdkTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Die Kontrollen umfassen alle 30 irreduziblen Polynome vom Grad acht, alle
Produkte für drei unterschiedliche Bytekörper, alle Quadrat- und
Inversionswerte, kleinere Körper, vorzeichenbehaftete Java-Eingaben,
falsche Pläne, Ressourcenstopps und Cancellation. Der Suchraum ist begrenzt;
die gewählte Additionskette wird nicht als global minimal ausgegeben.

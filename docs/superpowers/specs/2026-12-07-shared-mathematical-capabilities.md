# Gemeinsame mathematische Fähigkeiten unterhalb der SDKs

## Auftrag

Die Architekturprüfung vom 7. Dezember hat ausführbare Potenzketten, deren
Prüfer, die Auswahl von Folgenprognosen, Messplanung und Teile der aktiven
Versuchsauswahl in äußeren SDK-Klassen gefunden. Carsten hat die Umsetzung
aller empfohlenen Korrekturen beauftragt.

## Verbindlicher Umfang

1. Allgemeine Potenzketten, unabhängige Exponentenprüfung, bedingte
   Inversenwiederverwendung und die allgemeine Kompilierung ihres
   Multiplikationsplans werden im mathematischen Algorithmenmodul nutzbar.
   Die bisherigen öffentlichen SDK-Klassen bleiben kompatible Fassaden.
2. Folgenportfolio, Prognose, Exportbindung und die minimierende Auswahl
   einer unterscheidenden Zusatzmessung werden unterhalb des Discovery-SDK
   gemeinsam implementiert. Externe Quellenmetadaten bleiben im Adapter.
3. Die aktive Versuchsschleife wird ein Discovery-Dienst. Allgemeine
   Auswahl nach Informationsgewinn/Kosten und wiederholte Rauschschätzung
   gehören in das Mathematikmodul. Das SDK adaptiert öffentliche Typen und
   den vom Aufrufer kontrollierten Beobachtungs-Callback.
4. Jede ausgelagerte Fähigkeit erhält einen echten internen Aufrufweg und
   einen Test ohne SDK-Abhängigkeit. Vorhandene Produktpfade erhalten
   ausdrücklich auswählbare Zugänge, wo die nötigen Eingaben vorliegen.
5. Maven-ausführbare Architekturprüfungen kontrollieren die tatsächlichen
   POM-Abhängigkeiten, fehlende Rückabhängigkeiten und die gemeinsame
   Implementierung. Mathematische Gültigkeit, Prognoseentscheidungen,
   Arbeits-/Bitgrenzen, Abbruch, Herkunft und unabhängige Prüfung bleiben
   erhalten.

## Grenzen

- Java 25; Maven lokal ausführbar; vorhandene Abhängigkeiten und Caches nutzen.
- SDK-APIs und ihre Ergebnissemantik bleiben kompatibel.
- Keine Kopie eines mathematischen Algorithmus in SDK und Kern.
- Innere Module importieren keine `de.regelsuche.sdk`-Typen.
- `regelsuche-math-algorithms` hängt bereits von `regelsuche-search` ab.
  Suchintegration verwendet einen inneren Port und äußere Registrierung;
  eine Rückkante von Search auf Math Algorithms oder SDK ist unzulässig.
- Allgemeine Monoidverträge werden nicht auf modulare Gruppen verengt.
- Ein Beobachtungs-Callback wird ausschließlich für tatsächlich gekaufte
  Messungen und genau einmal je Kauf aufgerufen.
- Benchmarkverbesserungen werden nur nach gemessener Reproduktion behauptet.
- Die Daten, Schwellen und Schutzregeln vorhandener Prüfungen bleiben bestehen.

## Abnahme

Direkte Kern-/Discovery-Aufrufe und die bisherigen SDK-Aufrufe liefern für
dieselben Eingaben dieselben Ergebnisse und Status. Die Tests erfassen
Gegenbeispiele, Ressourcenlimits und Callback-Grenzen. Ein interner
Verbraucher verwendet den gemeinsamen Potenzplan; eine Discovery-Anwendung
verwendet gemeinsame Folgenprognose/Messplanung und aktive Versuchsteuerung.
Die gemeinsame Integration wird mit Java 25 und Maven geprüft, anschließend
unabhängig reviewed. Der tatsächliche veröffentlichte und geprüfte Commit
wird im Abschlussbericht genannt.

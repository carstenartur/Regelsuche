# Drei Bilanzformen auf identischen neuen Beobachtungen

Stand: 10. Dezember 2026. **Die schwache Positionsform bleibt opt-in.** Sie reduziert vier von sechs Fehlern gegenüber jeder Geschwindigkeitsvariante, verliert aber je einen bisherigen Treffer an der öffentlichen Trajektoriengrenze.

## Was tatsächlich verglichen wurde

Nach dem vollständig erhaltenen [ersten Originallauf](public-v1.md) wurde das [Folgeprotokoll](public-protocol-v2.md) in `799d00a` festgelegt. Die kleine optionale Kernankopplung liegt in `34d119b`; der vollständige ausführbare Vergleich wurde in `ef084a3` vor der Erhebung eingefroren. Der zuvor unabhängig geprüfte Baustein `WeakPositionBalance` bleibt die alleinige Implementierung der schwachen Positionsbilanz.

Die neuen Seeds **2 und 3** erzeugen je fünf zufällig gewählte Trajektorien in jeder der drei öffentlichen Welten. Alle drei Varianten sehen **genau dasselbe Messband**, mit demselben Hash und derselben ursprünglichen Positions-/Geschwindigkeitsrauschskalierung. Die vorgeschlagenen Kräfte, Massenexponenten, Quellengewichtsvarianten, Körperfelder, stationären Hypothesen und Grenzen sind identisch. Nur Bilanzform und Fensterlänge ändern sich:

- **V2:** ursprüngliche Geschwindigkeitsinkremente gegen Kraftintegrale über zwei Messintervalle.
- **V8:** dieselbe Geschwindigkeitsbilanz über acht Intervalle; kontrolliert den Effekt der größeren Fenster.
- **W8:** kompakte schwache Positionsbilanz über acht Intervalle, ohne gemessene Geschwindigkeiten in den Fitzeilen.

Die stationäre Hypothese verwendet weiterhin den getrennten Beobachtungstest auf ruhende Positionen und Geschwindigkeiten. Die W8-Fitzeile selbst liest keine Geschwindigkeit. Alle Varianten verwenden bekannte Anfangsgeschwindigkeiten bei der endgültigen Vorhersage. Der Test mit massiv verfälschten Geschwindigkeiten prüft die Invarianz bei mobilen Quellen; er behauptet nicht, dass die gesamte stationäre Modellwahl geschwindigkeitsfrei sei.

Jede Modellstruktur wird anhand ganzer zurückgehaltener Trajektorien gewählt. Das ausführbare Gesetz ist gespeichert, bevor der Originalevaluator aufgerufen wird. Die originalen Fälle und Referenzbahnen sind über die drei Arme gleich. Ausgabefehler sind mit derselben öffentlichen Weltvarianz normiert; Erklärungen und offizielle Annahme sind nicht bewertet.

## Alle achtzehn Ergebnisse

Die vollständigen [Einzelwerte](public-v2/scores.tsv), das [eingefrorene Manifest](public-v2/manifest.json) und die [Zusammenfassung](public-v2/summary.json) bleiben erhalten. Alle **18/18** Prognoseläufe sind endlich bewertet. Kein Fall ist ausgelassen; jede Variante hat sechs Versuche im Nenner.

| Öffentliche Welt | Seed | V2 | V8 | W8 |
| --- | ---: | ---: | ---: | ---: |
| circle | 2 | **0,002850** | 0,895253 | 0,102844 |
| circle | 3 | **0,004223** | **0,007607** | **0,000107** |
| ether | 2 | 0,301703 | **0,094501** | 0,178237 |
| ether | 3 | 0,370639 | 0,484373 | 0,398800 |
| hubble | 2 | 0,715245 | 0,245942 | 0,254748 |
| hubble | 3 | 3,756611 | 0,439840 | 0,157284 |

Fett markiert sind Werte strikt unter **0,1**. V2 erreicht **2/6**, V8 **2/6**, W8 **1/6**. W8 ist gegenüber V2 viermal genauer und zweimal schlechter; gegenüber V8 ebenfalls viermal genauer und zweimal schlechter. Dabei verliert W8 gegenüber beiden Vergleichsarmen einen bisherigen Schwellentreffer und gewinnt keinen neuen. Das größere Geschwindigkeitsfenster gewinnt den ether-Fall mit Seed 2 und verliert den circle-Fall mit Seed 2; seine Trefferzahl bleibt dadurch gleich.

Der starke Fehlerabfall im hubble-Fall mit Seed 3 von 3,7566 auf 0,1573 ist sichtbar, bleibt jedoch oberhalb der Grenze. Er darf den Verlust eines zuvor bestandenen Ringfalls nicht verdecken. Eine pauschale Wahl von W8 wäre auf diesem vollständigen Panel nach dem festgelegten Erfolgsmaß schlechter als der bisherige Default.

## Entscheidung und Grenzen

**Die Defaultoption bleibt die Geschwindigkeitsbilanz mit zwei Intervallen.** W8 ist eine ausführbare, begrenzte Alternative für explizite Aufrufer. Es wird keine automatische weltabhängige Auswahl eingebaut und kein nachträglich besser passender Seed als Erfolg ausgegeben.

Das Ergebnis spricht gegen die vereinfachte Erklärung, dass nur das Beobachtungsrauschen der Geschwindigkeiten die verbleibenden Fehler verursacht. Größere Fenster reduzieren Rauschen, können aber bei den nur zehn öffentlichen Messpunkten mehr Quadraturverzerrung oder schwächere Identifizierbarkeit erzeugen. Die Positionsform verwendet dieselbe verrauschte Geometrie in den Kraftmerkmalen; deren Unsicherheit ist durch die linke Rauschverstärkung allein nicht erfasst. Der Versuch isoliert diese Ursachen noch nicht vollständig.

Zwei begründete nächste Hypothesen bleiben **unimplementiert und ungeprüft** in diesem qualifizierten Stand:

1. **Dünn besetzte Quellengewichte:** Der aktuelle Vergleich erlaubt ein gemeinsames Gewicht oder unabhängige Gewichte aller Quellen. Ein kleiner, aus Trainingsdaten gewählter Quellenstützsatz könnte überflüssige Freiheitsgrade vermeiden. Auswahl und Regularisierung müssten innerhalb jedes Trajektorienfolds erfolgen; die Identität einer vermeintlichen Ankerquelle darf nicht vorgegeben werden.
2. **Gemeinsame Positionsvorhersage zur Auswahl:** Die interne, normierte Bilanzabweichung hat je Fenster und Bilanzform eine andere Bedeutung. Eine weitere Auswahl sollte Kandidaten anhand derselben zurückgehaltenen Positionsbahnen und desselben Integrationsbudgets vergleichen. Der Aufwand zusätzlicher Rollouts und deren numerische Fehler wären ausdrücklich mitzuzählen.

Neue Algorithmen oder Versuche hierzu sind nicht Teil dieses bereits qualifizierten PR. Die bisherigen drei öffentlichen Adapter bleiben ausführbar; daraus folgt weiterhin keine allgemeine Physiküberlegenheit oder ein direkter Vorsprung gegenüber allen Wettbewerbern.

## Evidenz und Reproduktion

Vor dem Lauf bestanden **15 gezielte Java-/SDK-Tests** und **36 Python-Tests**, einschließlich echter Java-Bridge-Ausführung, unveränderter Uniform-Messbanderzeugung, vollständigem 18er-Nenner, fehlgeschlagenen/abstinenten/nichtendlichen Kontrollen und abgewiesenen falschen Armoptionen. Der [Runtime-Nachweis](public-v2/runtime-confirmation.json) bestätigt nach dem letzten Lauf unveränderte Klassen- und JAR-Inhalte.

Mit dem in [V1 beschriebenen Java-Classpath](public-v1.md#lokale-reproduktion) und den gepinnten Originalabhängigkeiten:

```bash
python scripts/discover_physics/particle_balance_study.py \
  --upstream /path/to/DiscoverPhysics --output /tmp/particle-public-v2
```

Das erzeugt einen neuen Lauf mit eigenem Manifest. Die historischen Dateien werden nicht überschrieben. Die nachgelagerte Archivierung und Wiederherstellung ist in [evidence-packaging.md](evidence-packaging.md) beschrieben; sie ist ein Veröffentlichungsnachweis und keine nachträgliche Vorabregistrierung.

Der spätere [Qualitätsrefaktor](refactor-validation.md) erhält alle 30 gespeicherten V1-/V2-Fits exakt. Er korrigiert außerdem eine reine Erklärungsvorlage für künftige W8-Ausgaben: Die historischen TXT-Dateien verwendeten pauschal den Ausdruck Geschwindigkeitsinkremente. Der tatsächlich ausgeführte W8-Code und die gespeicherten Optionen verwendeten die schwache Positionsform. Die Erklärungstexte waren kein Wertungsbestandteil und bleiben im historischen Archiv unverändert.

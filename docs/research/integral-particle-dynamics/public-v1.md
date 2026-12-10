# Originalsimulator: erste Ausführung der drei fehlenden Formate

Stand: 10. Dezember 2026. **Alle zwölf Läufe sind endlich bewertbar; nur der Ringfall erreicht die öffentliche Trajektoriengrenze.** Erklärungsscore und offizielle Annahme wurden nicht geprüft.

Der [vorab festgelegte Versuch](public-protocol-v1.md) und die Adapter wurden in `6a0f0cb` eingefroren. Der unangetastete Veranstalterstand ist `33b7fa9df96de9c35744efd181ca7e5a8dd60ad5`. Quellen, Laufzeitversionen und Inhalte aller Java-Classpath-Einträge sind im [Manifest](public-v1/manifest.json) gebunden. Der zusätzliche [Nachweis nach dem letzten Lauf](public-v1/runtime-confirmation.json) bestätigt dieselben Runtime-Inhalte. Die Bewertung verwendet die echten `CircleEvaluator`, `EtherEvaluator` und `HubbleEvaluator`; der Lerner bekommt ausschließlich öffentliche Beobachtungen und erlaubte Kontrollparameter.

## Vollständiges Ergebnis

Fünf bezahlte Trajektorien je Lauf; das öffentliche Rauschen betrifft sowohl Positionen als auch Geschwindigkeiten, letztere mit der originalen Skalierung σ/Δt. Tabellenwerte sind die ursprüngliche mittlere quadratische Teilchenabweichung geteilt durch die jeweilige Veranstalter-Weltvarianz. Die Trajektoriengrenze ist strikt `< 0.1`.

| Vertrag / öffentliche Welt | Seed | Aktiv | Zufällig | Beide unter 0,1? |
| --- | ---: | ---: | ---: | --- |
| Ring / circle | 0 | 0,005084 | 0,005084 | ja |
| Ring / circle | 1 | 0,024346 | 0,024346 | ja |
| Massenbehaftete Proben / ether | 0 | 0,266759 | 0,747724 | nein |
| Massenbehaftete Proben / ether | 1 | 0,228129 | 0,217185 | nein |
| Massenbehaftete Proben / hubble | 0 | 6,272003 | 5,469328 | nein |
| Massenbehaftete Proben / hubble | 1 | 0,386043 | 0,613009 | nein |

Alle **12/12** deklarierten Läufe sind ausgewertet, keiner wurde ausgelassen oder nachträglich umklassifiziert. Jede Strategie erreicht **2/6** Trajektorienbestehen. Der aktive Arm ist in zwei Paaren genauer, in zwei gleich und in zwei schlechter. Im Ringfall führen fehlende unterscheidbare plausible Alternativen zu denselben Zufallsentscheidungen; der dortige Gewinn kommt von der neuen ausführbaren Modellklasse, nicht von aktiver Auswahl.

Die [Ergebnistabelle](public-v1/scores.tsv), [vollständige Zusammenfassung](public-v1/summary.json), alle zwölf Gesetze, Erklärungen und Messbänder bleiben zusammen erhalten. Der Evidenzauditor prüft den vollständigen Nenner, Originalnormalisierung, Budgets, Rauschstärke und unveränderte Artefakthashes. Dieser kleine Ausschnitt ist eine Entwicklungsprüfung bekannter öffentlicher Verträge. Er erlaubt keine Aussage über unbekannte Welten oder einen Vorsprung gegenüber allen Teilnehmern.

Die einzelnen Trialdateien liegen inzwischen [verlustfrei im Archiv](evidence-packaging.md); die Scoretabelle und originalen Manifeste sind weiterhin direkt lesbar. Nach Entpackung liefert derselbe Auditor exakt dieselbe Zusammenfassung. Die Archivierung verändert keinen historischen Messwert oder Quellhash.

## Bedeutung für die Abdeckung

Die drei zuvor fehlenden Verträge haben jetzt tatsächlich ausgeführte Adapter über denselben Java-Kern. Damit existieren Adapter für alle elf öffentlichen Weltverträge; die historischen acht anderen Ergebnisse wurden in diesem Versuch nicht wiederholt. Die neuen drei liefern endliche Prognosen, aber die beiden massenbehafteten Welten bleiben in sämtlichen vier Seed-/Strategiekombinationen oberhalb der Genauigkeitsgrenze. Die alten 44 Zeilen werden nicht umgeschrieben: Ihre damaligen drei unsupported-Verträge bleiben ein historischer Befund.

Der exportierte Python-Einstieg ruft den aufgezeichneten Java-25-Prozess auf. Seine Mathematik ist dieselbe immutable Java-Law; es gibt keinen zweiten Python-Kraftfitter oder -Integrator. Er benötigt den angegebenen SDK-Classpath. Er ist daher **keine alleinstehende Python-Einsendung** und wurde nicht extern eingereicht.

## Folgerung ohne Ursachenüberschätzung

Die Positions- und Geschwindigkeitsbeobachtungen sind für die bisher fehlenden Formate verfügbar; die tatsächliche Lücke war ein gemeinsames ausführbares Mehrteilchenmodell. Dieses wurde für den Ring erfolgreich ergänzt. Der niedrige synthetische Fehler überträgt sich auf die massenbehafteten Fälle nicht. Geschwindigkeitsrauschen, Fehler im beobachteten Geometrieinput, Trapezverzerrung, schwache Identifizierbarkeit oder eine zu enge Kraftfamilie sind mögliche Ursachen; der vorliegende Lauf trennt sie nicht.

Der nächste getrennt einzufrierende Versuch vergleicht auf neuen Seeds 2/3 und identischen fünf zufälligen Messbändern pro Welt drei Arme: Geschwindigkeitsbilanzen mit zwei Intervallen, Geschwindigkeitsbilanzen mit acht Intervallen und schwache Positionsbilanzen mit acht Intervallen. So lässt sich eine reine Fenstervergrößerung von einer veränderten Beobachtungsform unterscheiden. Alle achtzehn Ergebniszeilen und auch negative Resultate bleiben erhalten.

## Lokale Reproduktion

Der Java-Kern und das SDK müssen gebaut sein. `REGELSUCHE_PARTICLE_JAVA` bezeichnet Java 25; `REGELSUCHE_PARTICLE_CLASSPATH` umfasst die kompilierten SDK-/Abhängigkeitsklassen, Jackson-Databind samt Core/Annotations und den Ausgabeordner der Bridge:

```bash
javac -Xlint:all -Werror -cp "$REGELSUCHE_PARTICLE_CLASSPATH" \
  -d scripts/discover_physics/target/particle-bridge scripts/discover_physics/ParticleBridge.java
python -m unittest discover -s scripts/discover_physics -q
python scripts/discover_physics/public_suite.py \
  --upstream /path/to/DiscoverPhysics --worlds circle ether hubble \
  --seeds 0 1 --budget 5 --output /tmp/particle-public-v1
```

Der protokollierte lokale Lauf verwendet JAX 0.12.1, NumPy 2.3.5, SciPy 1.17.0, vier CPU-Affinitätskerne und ein Thread pro BLAS/OpenMP-Kontext; genauere Umgebungsdaten stehen im Manifest. Vor der Erhebung bestanden alle 31 Python-Tests einschließlich realem Java-Fit/-Export/-Selektor sowie acht Kern- und ein SDK-Test. Die erste synthetische Studie ist weiterhin unverändert an `88db5e2` gebunden.

# SIGTERM im verschachtelten Autorenprüfer

## Ergebnis und Geltungsbereich

Die isolierte Regression reproduziert den Integrationsfehler am unveränderten
Guard: Das reguläre `multiprocessing.Process.terminate()` eines Fork-Kindes
beendet auch den äußeren Prüfprozess mit `SIGKILL` (Exitcode −9). Mit der
minimalen PID-Bindung besteht die vollständige Bestätigungstreiber-Suite alle
**20 Tests ohne Fehler oder Auslassung**. Darunter sind die normale Beendigung
des Fork-Kindes, der vollständige Gruppencleanup nach Koordinatortod und der
vorhandene echte Autoren-Kontrollfall zur konstruierten Formel `x_0 + 1`.

Dies ist eine Infrastrukturkorrektur. Die eingefrorenen Modelle, nativen
Vorhersagen, ersten Symbolikurteile und Exportzertifikate werden dadurch nicht
verändert. Kein öffentlicher Benchmarkfall wurde für diese Kontrollen gelesen
oder wiederholt. Ein neuer Wettbewerbsscore wird nicht behauptet.

## Ursache

`confirmation_audit.bounded_process` startet den äußeren Diagnostikworker mit
`start_new_session=True`. Sein ursprünglicher Eltern-Tod-Schutz installiert
einen SIGTERM-Handler, der uneingeschränkt die aktuelle Prozessgruppe mit
SIGKILL beendet. Unter dem gebundenen CPython-3.12-Linux-Pfad erben per `fork`
gestartete Autoren-Kinder diesen Handler und dieselbe Prozessgruppe.

Der unveränderte Autorenauswerter begrenzt Teiloperationen mit
`multiprocessing.Process.join(timeout)` und `terminate()`. Das dabei an ein
noch lebendes Kind gesendete SIGTERM löst im ursprünglichen Stand den geerbten
Gruppen-Kill aus. Der äußere Auswerter verliert damit seinen Worker, obwohl nur
die innere Operation beendet werden sollte.

Der kontrollierte Ablauf belegt diesen Mechanismus dynamisch. Er beweist nicht,
dass jeder historische `worker_exit/-9` dieselbe Ursache hatte. Andere
SIGKILL-Quellen bleiben für einzelne ursprüngliche Abbrüche möglich. Der Befund
beruht auf Signalhandler- und Prozessgruppenvererbung, nicht auf einer
behaupteten Vererbung von Linux `PR_SET_PDEATHSIG`.

## Korrektur

Der Handler hält die ursprüngliche Guard-PID fest. Nur dieser Prozess führt
beim SIGTERM den Gruppen-Kill aus. In einem Fork-Nachfahren stellt der Handler
stattdessen `SIG_DFL` wieder her und sendet SIGTERM ausschließlich an den
eigenen Prozess. Das Kind endet regulär mit `-SIGTERM`, der äußere Guard kann
weiterarbeiten.

Der Guard behält die Eltern-Tod-Benachrichtigung, den vollständigen
Gruppencleanup und die Prüfung auf einen bereits verstorbenen erwarteten
Elternprozess. Der Java-Modus bleibt unverändert. Autorenauswerter, Startmethode,
Zeit- und Speichergrenzen sowie mathematische Verfahren werden nicht geändert.

## Kontrollen und erhaltene Fehlversuche

| Lauf | Quelle und Prüfung | Ergebnis |
| --- | --- | --- |
| RED | Ursprünglicher Guard mit neuer Fork-Kind-Regression | Erwarteter Fehler: äußerer Guard endet mit −9 statt 0 |
| Erster Kandidatenlauf | PID-Guard, vollständige Suite mit echtem Autoren-Kontrollfall | 19 Tests bestanden; eine Beobachtungsrace im neuen Gruppentest meldete `ProcessLookupError` beim Lesen eines gerade verschwundenen Prozesses |
| GREEN | Unveränderter PID-Guard, korrigierte Prozessbeobachtung, vollständige Suite | **20 bestanden, 0 Fehler, 0 Auslassungen** |
| RED mit endgültigem Teststand | Ursprünglicher Guard und exakt die endgültige Testdatei | Wieder erwarteter Fehler: −9 statt 0 |

Die Prozessbeobachtung behandelt nun sowohl `FileNotFoundError` als auch
`ProcessLookupError` als bereits beendeten Prozess. Andere Lesefehler werden
nicht verschluckt. Der Produktionsfix wurde für diese Testkorrektur nicht
verändert. Sämtliche genannten Logs und Receipts bleiben in `evidence/`
erhalten; `verification.json` bindet die endgültigen Quellen und Belege.

Die Fork-Kontrollen laufen in eigenen Sessions. Ein äußerer Zehn-Sekunden-
Wächter und abschließender Gruppencleanup verhindern zurückbleibende Worker.
Der Elterntodtest wartet auf atomar veröffentlichte PID-/Bereitschaftsdateien
und prüft sowohl den Guard als auch seinen Fork-Nachfahren. Die bestehende
direkte Eltern-Tod-Kontrolle bleibt erhalten.

## Erhalt des ursprünglichen Experiments

Der ursprüngliche Treiber ist im Quellstand
`1c975a9b2c1404daeff22e7b7ea2e8766f3a582d` erhalten. Der ursprüngliche
Runtime-Freeze mit SHA-256
`0e3cb6bc72c78ebc657b49266f200b93bceb7b48e0ba1415df528bb51f576b5b`
und `confirmation-20261212/EXECUTION.md` werden nicht umgeschrieben. Die für die
Regression verwendete ursprüngliche Guard-Datei ist bytegleich mit dem
veröffentlichten PR-Head `6cb857bb64f4c165c4c2681b00bba7f818c56fa9`.

Die jetzige Korrektur ist ein eigener Quellstand. Die bestehende
Runtime-Prüfung lässt ihn nicht unbemerkt an die Stelle des eingefrorenen
Erstlaufs treten. Ein späterer Einsatz erfordert eine neue Quellen-/Runtime-
Bindung und eine gesondert festgelegte Auswertungsentscheidung. Begonnene Fälle
des ursprünglichen Laufs werden nicht erneut gestartet oder ersetzt.

`source-bindings.json` bewahrt den vor der Ausführung erstellten statischen
Quellenbeleg einschließlich des damaligen Entwurfsstatus. Der spätere
dynamische Nachweis und die endgültige Testdatei sind separat in
`verification.json` gebunden.

## Reproduktion

Linux und die im ursprünglichen Ausführungsplan genannten Python-Abhängigkeiten
sind erforderlich. Die Tests verwenden ausschließlich konstruierte Eingaben.
Für die vollständigen 20 Kontrollen wird zusätzlich die anhand des vorhandenen
Manifests geprüfte Originalquelle des Autorenauswerters benötigt:

```bash
PYTHONHASHSEED=0 PYTHONDONTWRITEBYTECODE=1 \
PYTHONPATH=/path/to/analysis-deps \
ERBENCH_CONFIRMATION_AUTHOR_SOURCE=/path/to/verified/author-data \
python -B -m unittest discover -s scripts/erbench -p test_confirmation.py -v
```

Ohne `ERBENCH_CONFIRMATION_AUTHOR_SOURCE` wird der eine optionale echte
Autoren-Kontrollfall ausgelassen. Ein solcher Lauf ist kein Ersatz für den hier
aufgezeichneten vollständigen Nachweis.

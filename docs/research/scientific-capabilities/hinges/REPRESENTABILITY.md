# Darstellbarkeit und Diagnose der zwölf Knick-Testfamilien

Diese nachträgliche strukturelle Zuordnung ergänzt die eingefrorenen TSVs.
Sie verändert weder deren Erfolgszahlen noch den Generator und ist kein neuer
Entdeckungsversuch. „Darstellbar“ bezieht sich auf die Operatorensprache, nicht
auf Erreichbarkeit innerhalb der konkreten Such-, Parameter- oder Knotengrenzen.
„Diagnose“ bezeichnet den separaten Known-Structure-Fit der ursprünglichen Studie;
`NOT_RUN` bedeutet nicht, dass die Anpassung unmöglich wäre.

| Familie in der TSV | In der portablen Sprache des Ausgangsstands darstellbar? | Strukturgrund / heutige Grenze | Separater Known-Structure-Fit | Verfügbare Treffer breit → Knicke | Ausgewählt breit → Knicke |
| --- | --- | --- | --- | ---: | ---: |
| `one_knot` | Ja | Affine Terme und abs um eine Konstante. | 4/4 PASS | 0/4 → 4/4 | 0/4 → 4/4 |
| `two_knots` | Ja | Summe zweier verschobener abs-Terme. | 4/4 PASS | 0/4 → 4/4 | 0/4 → 4/4 |
| `additive_two_axes` | Ja | Additive Terme zweier Achsen; dritte Achse irrelevant. | 4/4 PASS | 0/4 → 4/4 | 0/4 → 4/4 |
| `hinge_product` | Ja | Positive Teile `(z+abs(z))/2` können multipliziert werden. Neuer Anbieter ist additiv. | NOT_RUN | 0/4 → 0/4 | 0/4 → 0/4 |
| `gaussian_pulse` | Ja | exp eines negativen Quadrats mit freien Skalen/Positionen. | NOT_RUN | 0/4 → 0/4 | 0/4 → 0/4 |
| `wave_packet` | Ja | Gaussian-Hülle mal Kosinus. | NOT_RUN | 0/4 → 0/4 | 0/4 → 0/4 |
| `jump` | Ja, unter der bereits vorhandenen Java-Math.pow-Semantik auf dem begrenzten Testintervall | `h = pow(0, abs(t-k)-(t-k))` wählt rechts und am Knoten den Wert eins, links null. Damit lassen sich die zwei überall definierten affinen Zweige kombinieren. Die tatsächlichen Knickvorschläge bleiben stetig. | NOT_RUN | 0/4 → 2/4 | 0/4 → 2/4 |
| `lazy_root` | Ja, für diese konkrete Funktion | `sqrt((abs(t)+t)/2) - .7*sqrt((abs(t)-t)/2)` ist auf dem Testbereich endlich. Daraus folgt kein allgemeiner Lazy-Branch-Operator. | NOT_RUN | 4/4 → 4/4 | 2/4 → 2/4 |
| `affine` | Ja | Addition und Multiplikation. | 4/4 PASS | 4/4 → 4/4 | 4/4 → 4/4 |
| `quadratic` | Ja | Addition, Multiplikation oder ganzzahlige Potenz. | 4/4 PASS | 4/4 → 4/4 | 4/4 → 4/4 |
| `stationary` | Ja | Affiner Trend plus Kosinus mit Phase. | 4/4 PASS | 4/4 → 4/4 | 4/4 → 4/4 |
| `noise` | Kein deterministisches Zielgesetz für die unabhängig neu gezogenen Werte | Endliche Punktinterpolation wäre keine Vorhersage des unabhängigen Rauschens. | NOT_RUN | 0/4 → 0/4 | 0/4 → 0/4 |

Die jeweils vier Fälle sind zwei Seeds und zwei Rauschstufen derselben Struktur.
Die zwei `jump`-Treffer belegen ausschließlich die numerische Schwelle auf
endlich vielen Prüfpunkten; die dabei gefundenen Knickmodelle sind stetige
Näherungen. Das ist von der Darstellbarkeit des Zielgesetzes zu unterscheiden.
Schon die Ausgangssprache erlaubte `Math.pow` mit einem formelwertigen Exponenten.
Mit `z = t-k` und `h = pow(0, abs(z)-z)` ist der Exponent links vom Knoten
positiv, rechts und am Knoten null. Der
[Java-25-Vertrag von Math.pow](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Math.html#pow(double,double))
liefert dafür null beziehungsweise eins. Auf dem begrenzten Fixture-Intervall
bleiben die Zwischenwerte endlich; `(1-h)*left(t) + h*right(t)` stellt den
konkreten Sprung zwischen den beiden affinen Zweigen bereits dar. Eine pauschale
Stetigkeitsaussage über diese ursprüngliche Operatorensprache wäre daher falsch.

Dieser Strukturbeleg zeigt weder, dass ein Generator die Formel vorschlägt, noch
dass der gemeinsame Fitter ihre Konstanten zuverlässig findet oder die
konservative Intervallprüfung sie zertifiziert. Der Known-Structure-Fit bleibt
`NOT_RUN`, beide Entdeckungszählungen bleiben unverändert. Ein abgegrenzter
Folgeversuch (E05) sollte diese Fragen ausdrücklich trennen: zuerst die
Darstellbarkeit und Auswertung der Sprungformel prüfen, dann separat die
Kandidatenbildung, die Anpassung freier Konstanten und die Intervallzertifizierung.

Die neue sign-Operation bietet für denselben Sprung mit `s = sign(t-k)` und
`h = 1 + (s-abs(s))/2` eine direktere algebraische Auswahl: h ist rechts und am
Knoten eins, links null. Beide affinen Zweige sind überall definiert. Für einen
allgemeinen Zweig wie `sqrt(t)` im falschen Halbintervall wäre bloßes
Multiplizieren mit null dagegen weiterhin ungültig. Eine allgemeine
Regimefähigkeit braucht deshalb einen ausdrücklichen Auswertungsvertrag.

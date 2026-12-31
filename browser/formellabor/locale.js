// Translate existing text nodes in place. Keep controls, handlers and measurement data intact.
const LabLocale = (() => {
  'use strict';
  const labels = new Map(Object.entries({
    'Regelsuche · Formellabor':'Regelsuche · Formellabor | Formula discovery',
    'Lokal im Browser':'Local processing',
    'Finde ein Modell für deine Messreihe und prüfe seine Vorhersagen. Die Berechnung läuft auf deinem Gerät.':
      'Find a model for your measurements and check its predictions. Calculations run on your device.',
    'Messwerte':'Measurements', 'Leeren':'Clear', 'Datei öffnen':'Open file',
    'Messreihe auswählen':'Choose a data set', 'Eigene Daten':'My data', 'Beispieldaten':'Sample data',
    'Anwendungen':'Applications', 'Kalibrierung':'Calibration', 'Leistung':'Electrical power',
    'Kurven':'Curves', 'Parabel':'Quadratic', 'Gerade':'Straight line', 'Kubische Kurve':'Cubic', 'Sinus':'Sine',
    'Wurzel':'Square root', 'Logarithmus':'Logarithm', 'Kosinus':'Cosine',
    'Exponentialfunktion':'Exponential', 'Tangens':'Tangent', 'Lineare Ebene':'Linear plane',
    'Differenz':'Difference', 'Produkt':'Product', 'Quotient':'Quotient',
    'Zeit;Strecke\n0;0,2\n1;2,3\n2;4,2\n…':'Time;Distance\n0;0.2\n1;2.3\n2;4.2\n…',
    'XLSX oder CSV öffnen oder Tabelle einfügen. Bei Dezimalkommas mit Semikolon oder Tabulator trennen.':
      'Open XLSX or CSV, or paste a table. Use semicolons or tabs to separate values that contain decimal commas.',
    'Kopfzeile':'Header row', 'Automatisch':'Automatic', 'Automatisch · ja':'Automatic · yes',
    'Automatisch · nein':'Automatic · no', 'Ja':'Yes', 'Nein':'No', 'Eingabe x':'Input x',
    'Ziel y':'Target y', 'Zweite Eingabe z (optional)':'Second input z (optional)',
    'Operatoren':'Operators', 'Alle Operatoren freigeben':'Allow all operators',
    'ERBench bevorzugen':'Prefer ERBench', 'Nur bevorzugte erlauben':'Allow only preferred operators',
    'Addition +':'Addition +', 'Subtraktion −':'Subtraction −', 'Produkt ×':'Product ×',
    'Potenz':'Power', 'Arkustangens':'Arctangent', 'Vorzeichen':'Sign', 'Betrag':'Absolute value',
    'Erlaubt':'Allowed', 'Bevorzugt':'Preferred', 'Aus':'Off', 'Ein':'On',
    'Letzte 20 % als Abschlusstest reservieren':'Reserve the last 20% for a final test',
    'Modelle auswählen':'Select models', 'Alle':'All', 'Nur Polynome':'Polynomials only', 'Keine':'None',
    'Formeln vergleichen':'Compare models', 'Formeln suchen':'Discover formulas', 'Arbeitsbereich':'Workspace', 'Modellvergleich':'Model comparison',
    'API-Export':'API export', 'Der Java-Kern wird im Browser gestartet …':'Starting the Java engine in the browser …',
    'Wähle die Spalten und starte den Vergleich.':'Choose your columns and run the comparison.',
    'Gewähltes Modell':'Selected model', 'Auswahlfehler · RMSE':'Selection error · RMSE',
    'Neuen Wert vorhersagen':'Predict a new value', 'Vorhersage berechnen':'Calculate prediction',
    'Messwerte und Vorhersage des gewählten Modells':'Measurements and selected model predictions',
    'Anpassung':'Fit', 'Prüfung':'Validation', 'Vorhersage':'Prediction', 'Nulllinie':'Zero line',
    'Abschlusstest':'Final test', 'Modellvergleich nach Fehler':'Models ranked by error',
    'Modell':'Model', 'Auswahl':'Selection', 'Vorhersagen als CSV':'Predictions as CSV',
    'Residuen anzeigen':'Show residuals', 'Kurve anzeigen':'Show curve', 'Wie wird ausgewählt?':'How are models selected?',
    'Anfrage vorbereiten':'Prepare a request', 'Symbolische Suche vorbereiten':'Set up a symbolic search',
    'Suchprofil':'Search profile', 'CPU-Budget in ms':'CPU budget in ms',
    'Symbolische Regression':'Symbolic regression', 'Signalanalyse':'Signal analysis',
    'Systemidentifikation':'System identification', 'Experimentell':'Experimental',
    'Anfrage als JSON':'Request as JSON', 'Trainingsdaten als CSV':'Training data as CSV',
    'Vollständige Java-Suche starten':'Run the full Java search',
    'Nur die Trainingsdaten gehen an die lokale JVM auf diesem Gerät.':
      'Only the training data go to the local JVM on this device.',
    'Suchbericht speichern':'Save search report', 'Wie nutze ich die Dateien?':'How do I use these files?',
    'Verfahren':'Methods', 'Zurücksetzen':'Reset', 'Name oder Kürzel':'Name or ID',
    'Verfahren filtern':'Filter methods', 'Anzeige der Verfahren':'Show methods',
    'Alle Verfahren':'All methods', 'Ein und Automatisch':'On and automatic', 'Eigene Änderungen':'Custom settings',
    'Kein Verfahren im Filter.':'No methods match the filter.',
    'Technik und Lizenzen':'Technology and licences', 'KI-Einsatz im Projekt':'AI use in the project',
    'Generative KI hat zur Entwicklung und zu den Tests beigetragen.':'Generative AI contributed to development and testing.'
  }));

  // Match complete text nodes by distinctive openings. The inline code in the API
  // instructions remains separate, including its endpoint and JSON field names.
  const help = [
    ['Die direkte Suche benötigt mindestens', 'Direct search requires at least eight fitting rows. Selection and final test rows remain in the browser.'],
    ['„Aus“ sperrt den Operator',
      '“Off” disables an operator in the lab and API export. “Preferred” prioritises it in the Java search. Discovery combines permitted terms. Quick comparison uses the selected families.'],
    ['„ERBench bevorzugen“ gibt',
      '“Prefer ERBench” prioritises the nine basic operators in ERBench reference formulas. Disabled operators stay disabled. “Allow only preferred operators” excludes all remaining operators, which can rule out suitable solutions.'],
    ['Potenz, tanh, Arkustangens',
      'Power, tanh, arctangent, sign, absolute value and named constants apply to discovery and the JVM. The lab uses multiplication for x² and x³. Fitted coefficients remain free.'],
    ['Die ersten neun Modelle verwenden',
      'The first nine models use x only. Select a second input to enable four more. The lab skips models with disabled operators. Without addition or multiplication it compares the permitted basic forms without fitting coefficients.'],
    ['10 bis 1.024 Zeilen. Bei nur einer Eingabe',
      'Use 10 to 1,024 rows. For a single input, x values must be distinct. Every fifth row outside the final test is used to select the model.'],
    ['Im Schnellvergleich passt für jedes',
      'The Java engine fits coefficients for each selected, permitted model if both addition and multiplication are enabled. Sine, cosine, tangent, exponential, square root and natural logarithm each get a scale and offset. Angles are in radians. Tangent is undefined at its poles. Square root requires x ≥ 0 and logarithm requires x > 0.'],
    ['Die Tabelle zeigt jeweils die Wurzel',
      'The table shows root mean square error in units of y. The model with the lowest selection error wins. For quick comparison, differences of at most 10⁻¹⁰ × max(1, max |y|) are ties, resolved by the order of the model list. The optional final test is excluded from fitting, selection and the tie threshold. The line connecting observations does not establish what happens between them. A small error does not prove an identity.'],
    ['Die Anzeige rundet Koeffizienten',
      'The display rounds coefficients to six significant digits. The full expression below uses x0 for x, x1 for z when present, and a decimal point.'],
    ['Die lokale Java-App kann die Suche',
      'The local Java app can run the search directly. The offline file exports a request for the Workbench. This request includes measurements.'],
    ['Die Operatoren und Konstanten aus dem Eingabebereich',
      'The selected operators and constants also apply to this request. The model selection applies only in the browser.'],
    ['Öffne in der Workbench',
      'In the Workbench, open “Formelsuche für Messwerte” and select “Formellabor-JSON laden”. Check the inputs and select “Formel suchen”. To use the API, POST the JSON with content type'],
    ['deiner eigenen Workbench.',
      'on your own Workbench. Use its configured authentication. In the response,'],
    ['Alternativ den Inhalt der CSV-Datei',
      'You can also paste the CSV data into “Formelsuche für Messwerte” and choose a profile and methods there. The CSV contains numbers only, with the target in the last column. The Workbench accepts 8 to 1,024 rows and up to 16 inputs.'],
    ['Ein Profilwechsel setzt die Verfahrensauswahl',
      'Changing the profile resets the methods and keeps the operators and constants. “On” still requires the prerequisites and budget. “Automatic” also checks suitability.'],
    ['Ich sichere für die Regel',
      'For the rule ln(1/z) = −ln(z), I confirm that z and 1/z are positive, real and finite throughout the domain.'],
    ['Die Java-Methode ScientificFormulaFit.fit',
      'The Java method ScientificFormulaFit.fit runs as JavaScript in a separate Web Worker. The lab uses the same Java fitting source as the JVM. The Java app processes search requests on this device.']
  ];
  const inline = new Map([['an','to'],['die Planung und','show the plan, while'],['und','and'],
    ['die ausgeführten Schritte.','show which steps ran.']]);

  const errors = new Map(Object.entries({
    'Die Tabelle ist größer als 1 MiB.':'The table exceeds 1 MiB.',
    'Die Datei ist größer als 1 MiB.':'The file exceeds 1 MiB.',
    'Bitte Text als UTF-8-CSV speichern.':'Save the text as a UTF-8 CSV file.',
    'Bitte CSV in UTF-8 verwenden.':'Use a UTF-8 CSV file.',
    'Öffne eine Datei oder füge Messwerte ein.':'Open a file or paste measurements.',
    'Mehr als 1.024 Messzeilen. Die Java-CLI unterstützt größere Dateien.':
      'More than 1,024 measurements. The Java CLI supports larger files.',
    'Bitte verwende 2 bis 128 Spalten mit Tabulator, Semikolon oder Komma als Trennzeichen.':
      'Use 2 to 128 columns separated by tabs, semicolons or commas.',
    'Unter der Kopfzeile fehlen Werte.':'The header has no data rows.',
    'Maximal 1.024 Messzeilen möglich.':'The limit is 1,024 measurements.',
    'Bitte Messwerte und Spalten prüfen.':'Check your measurements and columns.',
    'Wähle verschiedene Spalten für die Eingaben und das Ziel.':'Choose distinct columns for each input and the target.',
    'Der Modellvergleich benötigt mindestens 10 Zeilen.':'Comparing models requires at least 10 rows.',
    'Die API benötigt 8 bis 1.024 Zeilen außerhalb des Abschlusstests und 1 bis 16 Eingabespalten.':
      'The API requires 8 to 1,024 rows excluding the final test and 1 to 16 input columns.',
    'Die Datei wird noch eingelesen.':'The file is still loading.',
    'Mindestens fünf verschiedene Eingaben nötig. / At least five distinct inputs required.':'At least five distinct inputs required.',
    'Bitte eine ganze Zahl von 1 bis 2.000 Millisekunden wählen.':'Choose a whole number from 1 to 2,000 milliseconds.',
    'Maximal 16 Kandidatenanbieter dürfen gleichzeitig auf „Ein“ stehen.':'At most 16 candidate providers can be set to “On” at once.',
    'Die Anfrage überschreitet das Limit von 512 KiB.':'The request exceeds 512 KiB.',
    'Ungültige Aufteilung der Messwerte.':'Invalid data split.',
    'Keines der markierten Modelle lässt sich berechnen. Prüfe die erlaubten Operatoren und den Wertebereich der Daten.':
      'No selected model could be evaluated. Check permitted operators and the range of your data.',
    'Mit Abschlusstest sind mindestens 12 Zeilen nötig.':'Reserving a final test requires at least 12 rows.',
    'Wähle mindestens eine Modellfamilie.':'Select at least one model family.',
    'Bitte gültige Zahlen eingeben.':'Enter valid numbers.',
    'Der lokale Worker konnte die Berechnung nicht ausführen.':'The local worker could not perform the calculation.',
    'Die Berechnung hat das Zeitlimit von 10 Sekunden erreicht.':'The calculation reached the 10-second limit.'
  }));

  function error(message, lang) {
    if (lang !== 'en' || typeof message !== 'string') return message;
    const suffix = ' Der bisherige Text bleibt erhalten.';
    const keep = message.endsWith(suffix);
    const text = keep ? message.slice(0,-suffix.length) : message;
    const en = errors.get(text) ?? text
      .replace(/^Anführungszeichen in Zeile (\d+) prüfen\.$/,'Check quotation marks on line $1.')
      .replace(/^Offene Anführungszeichen in Zeile (\d+)\.$/,'Unclosed quotation mark on line $1.')
      .replace(/^Zeile (\d+) enthält (\d+) statt (\d+) Spalten\.$/,'Line $1 has $2 columns instead of $3.')
      .replace(/^Zeile (\d+), Spalte (\d+) enthält keine gültige Zahl\.$/,'Line $1, column $2 does not contain a valid number.')
      .replace(/^Bitte die Größenordnung in Zeile (\d+) verkleinern\.$/,'Reduce the magnitude of the values on line $1.')
      .replace(/^Zeile (\d+) enthält einen bereits verwendeten x-Wert\.$/,'Line $1 repeats an earlier x value.')
      .replace(/^Java-Suche · HTTP (\d+)$/,'Java search · HTTP $1');
    return keep ? en+' The previous text is unchanged.' : en;
  }

  function translation(de, el) {
    if (labels.has(de)) return labels.get(de);
    if (el.closest('.instructions') && inline.has(de)) return inline.get(de);
    const version = /^Regelsuche mit TeaVM (\S+)\. Wenn du deine Auswahl anhand des Abschlusstests/.exec(de);
    if (version) return 'Regelsuche with TeaVM '+version[1]+'. If you use the final test to revise your choice, use new measurements for an independent evaluation. The JVM Workbench provides the full symbolic search.';
    return help.find(([prefix])=>de.startsWith(prefix))?.[1];
  }

  // Save text, not markup. A second call updates new controls without restoring stale results.
  const originals = new WeakMap();
  function replace(node, lang, choose) {
    const current = node.nodeValue;
    let pair = originals.get(node);
    if (!pair || current !== pair.de && current !== pair.en) {
      const key = current.trim();
      if (!key) return;
      const en = choose(key);
      if (!en || key === en) return;
      pair = {de:current, en:current.replace(key,()=>en)};
      originals.set(node,pair);
    }
    if (current !== pair[lang]) node.nodeValue = pair[lang];
  }
  function apply(lang) {
    const target = lang === 'en' ? 'en' : 'de';
    document.documentElement.lang = target;
    if (typeof catalog !== 'undefined') {
      for (const entry of catalog.capabilities || []) labels.set(entry.titleDe,entry.description);
    }
    const selector = 'title, header .local, h1, h2, h3, p, a, label, small, summary, option, th, button, .caption, .key span, [data-en]';
    for (const el of document.querySelectorAll(selector)) {
      if (el.closest('#xcol,#ycol,#zcol,#extras,#ranking,#methods code,pre') && !el.hasAttribute('data-en')) continue;
      const en = el.childNodes.length === 1 ? el.dataset.en : null;
      for (const node of el.childNodes) {
        if (node.nodeType === Node.TEXT_NODE) replace(node,target,key=>en || translation(key,el));
      }
    }
    for (const el of document.querySelectorAll('[aria-label], [title], [placeholder], optgroup[label]')) {
      for (const name of ['aria-label','title','placeholder','label']) {
        const attr = el.getAttributeNode(name);
        if (attr) replace(attr,target,key=>el.getAttribute('data-en-'+name) || labels.get(key));
      }
    }
  }
  return Object.freeze({apply,error});
})();

'use strict';

const $ = id => document.getElementById(id);
const api = '/api/scientific-search';
const modes = {DISABLED: 'Aus', AUTO: 'Automatisch', ENABLED: 'Ein'};
const profiles = {
  STANDARD: 'Standard', SYMBOLIC_REGRESSION: 'Symbolische Regression',
  SIGNAL_ANALYSIS: 'Signalanalyse', SYSTEM_IDENTIFICATION: 'Systemidentifikation',
  EXPERIMENTAL: 'Experimentell'
};
const selectors = new Map();
let defaults;

const symbol = {ADD: '+', SUBTRACT: '−', MULTIPLY: '×', DIVIDE: '÷', POWER: 'xʸ',
  PI: 'π', E: 'e', SQRT_TWO: '√2', SQRT: '√x', ABS: '|x|'};
const operationMode = {allow: 'Erlaubt', prefer: 'Bevorzugt', exclude: 'Ausgeschlossen'};
const operators = new Map();
const constants = new Map();

function display(name) {
  return symbol[name] || name.toLowerCase();
}

function languageFields() {
  const preferred = [], allowed = [], named = [];
  for (const [name, select] of operators) {
    if (select.value !== 'exclude') allowed.push(name);
    if (select.value === 'prefer') preferred.push(name);
  }
  for (const [name, check] of constants) if (check.checked) named.push(name);
  const fields = {};
  if (allowed.length !== operators.size) fields.allowedOperators = allowed;
  if (preferred.length) fields.preferredOperators = preferred;
  if (named.length !== constants.size) fields.allowedConstants = named;
  return fields;
}

function updateLanguage() {
  const fields = languageFields();
  const allowed = fields.allowedOperators?.length ?? operators.size;
  const preferred = fields.preferredOperators?.length ?? 0;
  const named = fields.allowedConstants?.length ?? constants.size;
  $('counts').textContent = '· ' + allowed + ' erlaubt · ' + preferred + ' bevorzugt · ' + named +
    (named === 1 ? ' Konstante' : ' Konstanten');
  $('only').disabled = preferred === 0;
  for (const select of operators.values()) select.dataset.mode = select.value;
  invalidate();
}

function installLanguage(catalog) {
  for (const name of catalog.operators) {
    const label = document.createElement('label');
    const select = document.createElement('select');
    select.id = 'operator-' + name;
    select.setAttribute('aria-label', 'Operator ' + name);
    for (const [mode, title] of Object.entries(operationMode)) select.add(new Option(title, mode));
    select.onchange = updateLanguage;
    operators.set(name, select);
    label.append(display(name), select);
    $('operators').append(label);
  }
  for (const name of catalog.constants) {
    const label = document.createElement('label');
    label.className = 'check';
    const check = document.createElement('input');
    check.type = 'checkbox';
    check.id = 'constant-' + name;
    check.checked = true;
    check.onchange = updateLanguage;
    constants.set(name, check);
    label.append(check, display(name));
    $('constantList').append(label);
  }
  $('presetHint').textContent = 'Die ERBench-Vorwahl bevorzugt ' + catalog.erbenchPreset.map(display).join(', ') +
    '. Bereits ausgeschlossene Operatoren bleiben gesperrt.';
  $('erbench').onclick = () => {
    for (const [name, select] of operators) {
      if (select.value !== 'exclude') select.value = catalog.erbenchPreset.includes(name) ? 'prefer' : 'allow';
    }
    updateLanguage();
  };
  $('only').onclick = () => {
    for (const select of operators.values()) if (select.value !== 'prefer') select.value = 'exclude';
    updateLanguage();
  };
  $('all').onclick = () => {
    for (const select of operators.values()) select.value = 'allow';
    updateLanguage();
  };
  updateLanguage();
}

function validateImport(data, catalog) {
  const required = ['profile', 'overrides', 'data', 'positiveRealReciprocals', 'cpuMillis'];
  const keys = [...required, 'allowedOperators', 'preferredOperators', 'allowedConstants'];
  if (!data || typeof data !== 'object' || Object.keys(data).some(key => !keys.includes(key))
      || !catalog.profiles.some(profile => profile.name === data.profile)
      || typeof data.data !== 'string' || !data.data.trim() || typeof data.positiveRealReciprocals !== 'boolean'
      || !Number.isInteger(data.cpuMillis) || data.cpuMillis < 1 || data.cpuMillis > 2000
      || !data.overrides || typeof data.overrides !== 'object' || Array.isArray(data.overrides)
      || Object.entries(data.overrides).some(([name, value]) => !selectors.has(name) || !catalog.modes.includes(value))) {
    throw Error('Bitte eine exportierte Formellabor-Anfrage mit gültigem Profil, Messwerten und CPU-Budget auswählen.');
  }
  function names(key, options, fallback) {
    if (!Object.hasOwn(data, key)) return fallback;
    const values = data[key];
    if (!Array.isArray(values) || values.some(name => !options.includes(name)) || new Set(values).size !== values.length) {
      throw Error('Ungültige oder doppelte Einträge in ' + key + '.');
    }
    return values;
  }
  const allowed = names('allowedOperators', catalog.operators, catalog.operators);
  const preferred = names('preferredOperators', allowed, []);
  const named = names('allowedConstants', catalog.constants, catalog.constants);
  return {allowed, preferred, named};
}

function installImport(catalog, restore) {
  $('load').onclick = () => $('file').click();
  $('file').onchange = async () => {
    const file = $('file').files[0];
    if (!file) return;
    $('controls').disabled = true;
    $('source').dataset.error = 'false';
    $('source').textContent = 'Anfrage wird lokal gelesen …';
    try {
      if (file.size > 512 * 1024) throw Error('Die Anfrage darf höchstens 512 KiB groß sein.');
      const data = JSON.parse(await file.text());
      const {allowed, preferred, named} = validateImport(data, catalog);
      $('profile').value = data.profile;
      restore();
      for (const [name, mode] of Object.entries(data.overrides)) selectors.get(name).value = mode;
      for (const [name, select] of operators) {
        select.value = preferred.includes(name) ? 'prefer' : allowed.includes(name) ? 'allow' : 'exclude';
      }
      for (const [name, check] of constants) check.checked = named.includes(name);
      $('cpu').value = data.cpuMillis;
      $('data').value = data.data;
      $('domain').checked = data.positiveRealReciprocals;
      updateLanguage();
      $('source').textContent = file.name + ' geladen. ' + (data.positiveRealReciprocals
        ? 'Bitte die Zusicherung zum Definitionsbereich prüfen.' : 'Bereit für die Suche.');
    } catch (error) {
      $('source').dataset.error = 'true';
      $('source').textContent = error instanceof SyntaxError ? 'Ungültige JSON-Datei.' : error.message;
    } finally {
      $('controls').disabled = false;
      $('file').value = '';
    }
  };
}

function sample() {
  $('source').textContent = '';
  $('domain').checked = false;
  $('data').value = Array.from({length: 24}, (_, i) => [i, 2 * i + 3].join(',')).join('\n');
  invalidate();
}

function overrides() {
  return Object.fromEntries([...selectors].filter(([name, select]) => defaults[name] !== select.value)
    .map(([name, select]) => [name, select.value]));
}

function invalidate() {
  $('result').hidden = true;
  $('status').textContent = '';
  if (defaults) $('changes').textContent = '(' + Object.keys(overrides()).length + ' geändert)';
}

function install(catalog) {
  for (const profile of catalog.profiles) {
    $('profile').add(new Option(profiles[profile.name] || profile.name, profile.name));
  }
  for (const cap of catalog.capabilities) {
    const row = document.createElement('div');
    row.className = 'option';
    const label = document.createElement('label');
    label.textContent = cap.titleDe;
    const hint = document.createElement('small');
    hint.textContent = cap.name + ' · ' + cap.phase;
    hint.title = cap.description;
    hint.lang = 'en';
    label.append(hint);
    const select = document.createElement('select');
    select.id = label.htmlFor = 'cap-' + cap.name;
    for (const mode of catalog.modes) select.add(new Option(modes[mode] || mode, mode));
    selectors.set(cap.name, select);
    row.append(label, select);
    $('options').append(row);
    select.addEventListener('change', invalidate);
  }
  function restore() {
    defaults = catalog.profiles.find(p => p.name === $('profile').value).defaults;
    for (const [name, select] of selectors) select.value = defaults[name];
    $('domain').checked = false;
    invalidate();
  }
  $('filter').oninput = () => {
    const key = $('filter').value.toLowerCase();
    for (const row of $('options').children) {
      const label = row.firstChild;
      row.hidden = !(label.textContent + ' ' + label.lastChild.title).toLowerCase().includes(key);
    }
  };
  $('reset').onclick = $('profile').onchange = restore;
  $('example').onclick = sample;
  for (const id of ['cpu', 'domain']) $(id).oninput = invalidate;
  $('data').oninput = () => {
    $('source').textContent = '';
    $('domain').checked = false;
    invalidate();
  };
  restore();
  installLanguage(catalog);
  installImport(catalog, restore);
  sample();
  $('controls').disabled = false;
}

function rows(id, values, show) {
  const elements = values.map(value => {
    const item = document.createElement('li');
    item.textContent = show(value);
    return item;
  });
  $(id).replaceChildren(...elements);
  $(id).parentElement.hidden = !elements.length;
}

async function request(options) {
  const response = await fetch(api, options);
  if (!response.ok) throw new Error(await response.text() || 'HTTP ' + response.status);
  return response.json();
}

function errorMessage(error) {
  $('status').dataset.error = 'true';
  const message = error.message
    .replace('Invalid feature count in observation ', 'Ungültige Spaltenzahl in Messzeile ')
    .replace('Expected a finite number in observation ', 'Endlichen Zahlenwert eintragen in Messzeile ')
    .replace('At least eight observations required', 'Mindestens acht Messzeilen eintragen')
    .replace('Row limit exceeded', 'Höchstens 1.024 Messzeilen eintragen');
  $('status').textContent = 'Fehler · ' + message;
}

$('search').onsubmit = async event => {
  event.preventDefault();
  $('status').dataset.error = 'false';
  $('status').textContent = 'Formel wird gesucht …';
  $('controls').disabled = true;
  $('result').hidden = true;
  try {
    const run = await request({
      method: 'POST', headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({profile: $('profile').value, data: $('data').value, overrides: overrides(),
        cpuMillis: $('cpu').valueAsNumber, positiveRealReciprocals: $('domain').checked, ...languageFields()})
    });
    $('formula').textContent = run.formula ?? 'Keine validierte Formel verfügbar';
    const reasons = {'ranked predictor': 'bestes bewertetes Modell', 'retained original': 'ursprüngliche Formel beibehalten',
      'holdout or budget rejected refinement': 'Verfeinerung wegen Prüfdaten oder Budget verworfen'};
    $('summary').textContent = (profiles[run.profile] || run.profile) + ' · ' + run.ranked +
      ' Kandidaten · ' + (run.termination === 'COMPLETED' ? 'abgeschlossen' : run.termination) + ' · ' +
      (reasons[run.selectionReason] || run.selectionReason);
    rows('decisions', run.decisions, d => d.name + ' · ' + (d.active ? 'eingeplant' : 'ausgelassen') + ' · ' + d.reason);
    rows('stages', run.stages, s => s.name + ' · ' + s.proposed + ' vorgeschlagen · ' + s.accepted + ' akzeptiert');
    $('result').hidden = false;
    $('status').textContent = 'Suche beendet.';
    $('result').scrollIntoView({block: 'nearest'});
  } catch (error) {
    errorMessage(error);
  } finally {
    $('controls').disabled = false;
  }
};
request().then(install).catch(errorMessage);

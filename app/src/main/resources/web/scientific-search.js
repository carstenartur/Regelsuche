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

function sample() {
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
    label.textContent = cap.name;
    const hint = document.createElement('small');
    hint.textContent = cap.phase + ' · ' + cap.description;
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
    for (const row of $('options').children) row.hidden = !row.firstChild.textContent.toLowerCase().includes(key);
  };
  $('reset').onclick = $('profile').onchange = restore;
  $('example').onclick = sample;
  for (const id of ['cpu', 'domain', 'data']) $(id).oninput = invalidate;
  restore();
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
        cpuMillis: $('cpu').valueAsNumber, positiveRealReciprocals: $('domain').checked})
    });
    $('formula').textContent = run.formula ?? 'Keine validierte Formel verfügbar';
    $('summary').textContent = (profiles[run.profile] || run.profile) + ' · ' + run.ranked +
      ' Kandidaten · ' + run.termination + ' · ' + run.selectionReason;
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

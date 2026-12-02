/* Operational telemetry is a separate record. Only a completed receipt links to the retained mathematical workspace. */
(() => {
    'use strict';
    const base = '/api/discovery-runs/operations';
    const $ = (id) => document.getElementById(id);
    const uuid = /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
    const states = {RUNNING: 'Läuft', CANCELLING: 'Stopp angefordert', PAUSING: 'Pause angefordert', PAUSED: 'Pausiert', COMPLETED: 'Abgeschlossen',
        CANCELLED: 'Abgebrochen', INTERRUPTED: 'Unterbrochen', FAILED: 'Fehlgeschlagen'};

    // Mirror AssumptionSignature.normalizeExpression for admission comparison only.
    // Java trim and default regex whitespace are intentionally not JS Unicode trim/\s.
    function canonicalPremises(values) {
        const trim = (value) => value.replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '');
        const strip = (value) => {
            while (value.length > 1 && value.startsWith('(') && value.endsWith(')')) {
                value = trim(value.slice(1, -1));
            }
            return value;
        };
        return [...new Set(values.map((value) => {
            let text = trim(value).replaceAll('≠', '!=').replace(/[ \t\n\r\f\v]+/g, ' ')
                .replace(/^not\(([^\u0085\u2028\u2029]*)=0\)$/, '$1 != 0')
                .replace(/[ \t\n\r\f\v]*!=[ \t\n\r\f\v]*/g, ' != ')
                .replace(/[ \t\n\r\f\v]*>=[ \t\n\r\f\v]*/g, ' >= ')
                .replace(/[ \t\n\r\f\v]*<=[ \t\n\r\f\v]*/g, ' <= ')
                .replace(/[ \t\n\r\f\v]*>(?!=)[ \t\n\r\f\v]*/g, ' > ')
                .replace(/[ \t\n\r\f\v]*<(?!=)[ \t\n\r\f\v]*/g, ' < ');
            text = trim(text);
            const split = text.indexOf(' != ');
            if (split >= 0) {
                const left = strip(trim(text.slice(0, split))), right = strip(trim(text.slice(split + 4)));
                const blank = (operand) => /^[\t-\r\x1c-\x20\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]*$/.test(operand);
                if (['0', '0.0'].includes(left) && !blank(right)) text = right + ' != 0';
                else if (['0', '0.0'].includes(right) && !blank(left)) text = left + ' != 0';
            }
            return text;
        }))].sort();
    }

    function validProgress(work, budget) {
        const record = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);
        const count = (value) => Number.isSafeInteger(value) && value >= 0;
        const minimum = (value) => value == null || (record(value) && count(value.value)
            && typeof value.expression === 'string' && value.expression.trim().length > 0
            && typeof value.stateCanonicalHash === 'string' && value.stateCanonicalHash.trim().length > 0);
        return record(work) && [work.events, work.visited, work.queued, work.generated].every(count)
            && work.visited <= budget && record(work.pruned)
            && Object.entries(work.pruned).every(([reason, value]) => reason.trim().length > 0 && count(value))
            && minimum(work.fewestTokens) && minimum(work.fewestAstNodes);
    }

    function attach(openRun, responseReply) {
        let epoch = 0, timer, selected, admittedPremises, admittedExecution;
        const status = $('nativeSearchStatus'), progress = $('nativeSearchProgress'), premisesView = $('nativeSearchPremises');
        const start = $('startNativeSearch'), stop = $('stopNativeSearch'), pause = $('pauseNativeSearch'), result = $('openNativeResult');
        const historySelect = $('nativeOperationHistory'), historyDetails = $('nativeSearchHistory');
        const historyStatus = $('nativeOperationHistoryStatus');
        let historyEpoch = 0;
        function selectHistory(id) {
            if (id && !Array.from(historySelect.options).some((option) => option.value === id)) {
                historySelect.add(new Option(id, id));
            }
            historySelect.value = id || '';
        }
        async function request(path, options) {
            return JSON.parse((await responseReply(await fetch(base + path, {cache: 'no-store', ...options}))).raw);
        }
        function begin(preserveBinding = false) {
            clearTimeout(timer);
            if (!preserveBinding) {
                admittedPremises = undefined;
                admittedExecution = undefined;
            }
            result.hidden = true;
            start.disabled = true;
            stop.disabled = pause.disabled = true;
            status.dataset.state = '';
            status.textContent = 'Suchauftrag laden …';
            progress.textContent = '';
            premisesView.textContent = '';
            $('nativeSearchMinima').textContent = '';
            selected = undefined;
            return ++epoch;
        }
        function fail(token, error) {
            if (epoch !== token) return;
            clearTimeout(timer);
            selected = undefined;
            result.hidden = true;
            progress.textContent = '';
            premisesView.textContent = '';
            $('nativeSearchMinima').textContent = '';
            status.dataset.state = 'ERROR';
            status.textContent = 'Suchauftrag konnte nicht geladen werden · ' + error.message;
            start.disabled = false;
            stop.disabled = pause.disabled = true;
        }
        async function read(id, token) {
            try {
                present(await request('/' + id), id, token);
            } catch (error) { fail(token, error); }
        }
        function present(envelope, expected, token, submitted) {
            if (token !== epoch) return;
            const op = envelope.operation;
            if (envelope.schema !== 'regelsuche.native-search-operation/v1' || !uuid.test(op?.operationId)
                    || (expected && op.operationId !== expected) || !Object.hasOwn(states, op.status)) {
                throw new Error('Unpassendes Ausführungsprotokoll');
            }
            if (typeof op.source !== 'string' || !op.source.trim() || op.source.length > 256
                    || !['small', 'extended'].includes(op.profile) || !/^[0-9a-f]{40}$/.test(op.repositoryRevision)
                    || !op.budget || typeof op.budget !== 'object' || Array.isArray(op.budget)
                    || !Number.isSafeInteger(op.budget.maxVisitedExpressions) || op.budget.maxVisitedExpressions <= 0) {
                throw new Error('Ungültige gebundene Ausführungsparameter');
            }
            if (submitted && (op.source !== submitted.source || op.profile !== submitted.profile)) {
                throw new Error('Suchauftrag entspricht nicht der Eingabe');
            }
            const complete = op.status === 'COMPLETED';
            if (complete ? typeof op.workspaceRunId !== 'string' || !/^sha256:[0-9a-f]{64}$/.test(op.workspaceRunId)
                    : op.workspaceRunId != null) {
                throw new Error('Ungültige Ergebnisbindung des Suchauftrags');
            }
            const executionBinding = JSON.stringify([op.source, op.profile, op.repositoryRevision,
                Object.entries(op.budget).sort(([a], [b]) => a.localeCompare(b))]);
            if (admittedExecution !== undefined && admittedExecution !== executionBinding) {
                throw new Error('Gebundene Ausführungsparameter haben sich geändert');
            }
            admittedExecution = executionBinding;
            const premises = op.assumptions === undefined ? [] : op.assumptions;
            if (!Array.isArray(premises) || premises.length > 16 || premises.some((value) =>
                    typeof value !== 'string' || !value.trim() || value.length > 256)) {
                throw new Error('Ungültiger gebundener Annahmenkontext');
            }
            const premiseBinding = JSON.stringify(premises);
            if (submitted && JSON.stringify(canonicalPremises(submitted.assumptions || [])) !== premiseBinding) {
                throw new Error('Suchauftrag entspricht nicht der Eingabe · Anfangsprämissen');
            }
            if (admittedPremises !== undefined && admittedPremises !== premiseBinding) {
                throw new Error('Gebundener Annahmenkontext hat sich geändert');
            }
            if (!validProgress(op.progress, op.budget.maxVisitedExpressions)) {
                throw new Error('Ungültige Fortschrittsdaten des Suchauftrags');
            }
            admittedPremises = premiseBinding;
            premisesView.textContent = 'Gebundene Anfangsprämissen: ' + (premises.join(' · ') || 'Keine');
            selected = op;
            const live = ['RUNNING', 'CANCELLING', 'PAUSING', 'PAUSED'].includes(op.status);
            start.disabled = live;
            stop.disabled = !live || op.status === 'CANCELLING';
            pause.disabled = !live || op.status === 'CANCELLING';
            pause.textContent = op.status === 'PAUSING' || op.status === 'PAUSED' ? 'Fortsetzen' : 'Pausieren';
            status.dataset.state = op.status;
            const summary = states[op.status] + ' · ' + op.source + (op.terminalReason ? ' · ' + op.terminalReason : '');
            if (status.textContent !== summary) status.textContent = summary;
            const work = op.progress;
            const pruned = Object.entries(work.pruned).map(([reason, count]) => reason + ' ' + count).join(', ');
            progress.textContent = 'Besucht ' + work.visited + ' von ' + op.budget.maxVisitedExpressions
                + ' · Restliches Zustandsbudget ' + (op.budget.maxVisitedExpressions - work.visited)
                + ' · Wartend ' + work.queued + ' · Generiert ' + work.generated + ' · Ereignisse ' + work.events
                + ' · Verworfen ' + (pruned || '0') + (live ? ' · Gesamtarbeit unbekannt' : '');
            const minima = [ ['Token', work.fewestTokens], ['AST-Knoten', work.fewestAstNodes] ]
                .filter(([, minimum]) => minimum).map(([label, minimum]) => label + ' ' + minimum.value + ' · ' + minimum.expression);
            $('nativeSearchMinima').textContent = minima.length ? 'Kleinste besuchte Formen · ' + minima.join(' / ') : '';
            result.hidden = op.status !== 'COMPLETED' || !/^sha256:[0-9a-f]{64}$/.test(op.workspaceRunId);
            const url = new URL(location.href);
            url.searchParams.set('operation', op.operationId);
            if (url.href !== location.href) history.replaceState(null, '', url);
            if (historyDetails.open) selectHistory(op.operationId);
            if (live) timer = setTimeout(() => read(op.operationId, token), 350);
        }
        $('nativeSearchForm').addEventListener('submit', async (event) => {
            event.preventDefault();
            const token = begin();
            try {
                const assumptions = $('nativeSearchAssumptions').value.split(/\r?\n/).map((value) => value.trim()).filter(Boolean);
                const input = {source: $('nativeSearchSource').value, profile: $('nativeSearchProfile').value, startPaused: $('nativeStartPaused').checked};
                if (assumptions.length) input.assumptions = assumptions;
                present(await request('', {method: 'POST', headers: {'Content-Type': 'application/json'},
                    body: JSON.stringify(input)}), '', token, input);
            } catch (error) { fail(token, error); }
        });
        async function control(action) {
            if (!selected) return;
            const id = selected.operationId, token = begin(true);
            try { present(await request('/' + id + '/' + action, {method: 'POST'}), id, token); }
            catch (error) { fail(token, error); }
        }
        stop.addEventListener('click', () => control('cancel'));
        pause.addEventListener('click', () => control(['PAUSED', 'PAUSING'].includes(selected?.status) ? 'resume' : 'pause'));
        result.addEventListener('click', () => {
            if (selected?.status === 'COMPLETED') openRun(selected.workspaceRunId);
        });
        historyDetails.addEventListener('toggle', async () => {
            const requestEpoch = ++historyEpoch;
            if (!historyDetails.open) return;
            historyStatus.textContent = 'Protokolle laden …';
            try {
                const ids = await request('');
                if (requestEpoch !== historyEpoch || !historyDetails.open) return;
                if (!Array.isArray(ids) || ids.length > 256 || !ids.every((id) => typeof id === 'string' && uuid.test(id))) {
                    throw new Error('Ungültiges Verzeichnis');
                }
                historySelect.replaceChildren(new Option('Auftrag wählen', ''), ...ids.map((id) => new Option(id, id)));
                selectHistory(selected?.operationId);
                historyStatus.textContent = '';
            } catch (error) {
                if (requestEpoch === historyEpoch && historyDetails.open) {
                    historyStatus.textContent = 'Protokolle konnten nicht geladen werden · ' + error.message;
                }
            }
        });
        historySelect.addEventListener('change', () => {
            if (uuid.test(historySelect.value)) read(historySelect.value, begin());
        });
        const saved = new URLSearchParams(location.search).get('operation');
        if (uuid.test(saved)) {
            if (!new URLSearchParams(location.hash.slice(1)).has('run')) document.querySelector('[data-tab="runs"]').click();
            read(saved, begin());
        }
    }
    window.RegelsucheNativeSearch = Object.freeze({attach});
})();

/* Presentation only. Candidate, edge and provenance correlation is owned by the dossier state adapter. */
(() => {
    'use strict';
    const labels = {RULE_RADAR: 'Regelradar', PROOF_OBLIGATIONS: 'Beweisverpflichtung', SEARCH_GRAPH: 'Graphkante', PATH_REPLAY: 'Replay'};
    function add(parent, tag, value) {
        const node = document.createElement(tag);
        if (value !== undefined) node.textContent = value;
        parent.appendChild(node);
        return node;
    }
    function button(parent, label, action) {
        const item = add(parent, 'button', label);
        item.type = 'button';
        item.addEventListener('click', action);
        return item;
    }
    function compareDescriptions(parent, comparison) {
        const table = add(parent, 'table');
        add(table, 'caption', 'Rohe Beschreibungsmaße');
        const header = add(add(table, 'thead'), 'tr');
        for (const name of ['Maß', 'Quelle', 'Endkandidat']) add(header, 'th', name).scope = 'col';
        const body = add(table, 'tbody');
        for (const [field, label] of [
            ['tokenCount', 'Tokens'], ['astNodeCount', 'AST-Knoten'], ['operatorCount', 'Operatoren'],
            ['numericBitLength', 'Bitlänge der Zahlen'], ['semanticValueOccurrences', 'Teilwertvorkommen'],
            ['distinctSemanticValues', 'Verschiedene Teilwerte'], ['repeatedSemanticValueSavings', 'Eingesparte Wiederholungen'],
            ['variableSymbols', 'Variablen'], ['functionSymbols', 'Funktionen']
        ]) {
            const row = add(body, 'tr');
            add(row, 'th', label).scope = 'row';
            for (const side of [comparison.source, comparison.candidate]) {
                const value = side.description[field];
                add(row, 'td', Array.isArray(value) ? (value.join(', ') || 'keine') : value);
            }
        }
    }
    function showSuccessors(parent, label, observation) {
        add(parent, 'p', 'Ausgeführte Nachfolger ' + observation.oneStepSuccessors.length
            + (observation.successorsTruncated ? ' · Budget ausgeschöpft' : ' · Inventarabfrage abgeschlossen'));
        if (!observation.oneStepSuccessors.length) return;
        const list = add(parent, 'ol');
        list.setAttribute('aria-label', label);
        for (const step of observation.oneStepSuccessors) {
            const item = add(list, 'li');
            add(item, 'code', step.target);
            add(item, 'div', 'Regel ' + step.rule + ' · Paket ' + step.pack + ' · Lizenz ' + step.license);
            add(item, 'div', 'Voraussetzungen · ' + (step.requiredAssumptions.join(', ') || 'keine'));
            const identity = add(item, 'details');
            add(identity, 'summary', 'Anwendungs-ID');
            add(identity, 'code', step.applicationKey);
        }
    }
    function guards(parent, evaluations) {
        for (const value of evaluations) {
            const row = add(parent, 'p', value.requirement + ' · ' + value.result + (value.conflicting ? ' · Konflikt' : ''));
            row.dataset.reviewGuard = value.conflicting ? 'CONFLICT' : value.result;
            for (const witness of value.evidence) {
                add(parent, 'p', witness.evaluatorId + ' · ' + witness.result + ' · ' + witness.explanation);
            }
        }
    }
    function reviewPremises(parent, kind, label, values) {
        const group = add(parent, 'div');
        group.dataset.reviewPremises = kind;
        add(group, 'h5', label);
        if (!values.length) {
            add(group, 'p', 'Keine Prämissen');
            return;
        }
        const list = add(group, 'ul');
        values.forEach(value => add(list, 'li', value));
    }
    function show(parent, data, role, raw) {
        const step = data.selectedStep, move = data.radar;
        const outcome = add(parent, 'section');
        outcome.setAttribute('aria-labelledby', 'candidateStepReviewHeading');
        add(outcome, 'h4', labels[role] + ' · ' + step.rule).id = 'candidateStepReviewHeading';
        add(outcome, 'p', step.source + ' → ' + step.target);
        add(outcome, 'p', 'Vorkommen ' + (data.occurrence.length ? data.occurrence.join('.') : 'root') + ' · '
            + data.subtreeBefore + ' → ' + data.subtreeAfter);
        add(outcome, 'p', 'Kandidat ' + data.candidateId + ' · Kante ' + data.edgeSequence);
        if (role === 'RULE_RADAR') {
            add(outcome, 'p', data.radarStatus + (move ? ' · ' + move.candidateId + ' · ' + move.sourceReference : ''));
            add(outcome, 'p', 'Schrittvergleich · AST-Knoten ' + data.sourceMetrics.astNodeCount + ' → ' + data.targetMetrics.astNodeCount
                + ' · Verschiedene Teilwerte ' + data.sourceMetrics.distinctSemanticValues + ' → ' + data.targetMetrics.distinctSemanticValues);
            const comparison = data.candidateComparison;
            const frontier = add(outcome, 'details');
            add(frontier, 'summary', 'Quelle und Endkandidat · Rohmaße, bekannte Formen und ausgeführte Nachfolger');
            compareDescriptions(frontier, comparison);
            add(frontier, 'p', 'Suchgrenzen je Ausdruck · bis zu ' + comparison.successorLimit
                + ' Nachfolger · maximaler AST-Zuwachs ' + comparison.maxAstIncrease);
            add(frontier, 'p', 'Beobachtete neue unbedingte Regelanwendungen · ' + (comparison.observedGainedRules.join(', ') || 'keine'));
            add(frontier, 'p', 'Nur an der Quelle beobachtet · ' + (comparison.observedLostRules.join(', ') || 'keine'));
            for (const [name, observation] of [['Quelle', comparison.source], ['Endkandidat', comparison.candidate]]) {
                add(frontier, 'h5', name + ' · ' + observation.expression);
                add(frontier, 'p', 'Syntax-ID ' + observation.syntaxHash + ' · Werte-DAG ' + observation.semanticValueDigest);
                showSuccessors(frontier, name === 'Quelle' ? 'Folgeschritte der Quelle' : 'Folgeschritte des Endkandidaten', observation);
                add(frontier, 'p', 'Katalogtreffer ' + observation.recognition.matches.length + ' · ' + (observation.recognition.complete ? 'Scan abgeschlossen' : 'Scan unvollständig'));
                for (const match of observation.recognition.matches) add(frontier, 'p', match.structureId + ' · '
                    + (match.occurrencePath.childIndexes.join('.') || 'root') + ' · ' + match.provenance);
            }
            if (!data.guards.length) add(outcome, 'p', 'Die angewandte Regel deklariert an diesem Vorkommen keine Voraussetzungen.');
            guards(outcome, data.guards);
        } else if (role === 'PROOF_OBLIGATIONS') {
            const verification = add(outcome, 'p', 'Gleichheitsprüfung · ' + data.verificationStatus);
            verification.dataset.verificationStatus = data.verificationStatus;
            if (data.verificationStatus === 'OUTSIDE_BOUNDED_POLYNOMIAL_FRAGMENT') {
                add(outcome, 'p', 'Der Polynomprüfer unterstützt diesen Ausdruck nicht. Die gebundene Gleichheitsverpflichtung bleibt offen.');
            } else if (data.verificationStatus === 'UNSUPPORTED_TYPED_OBLIGATION') {
                add(outcome, 'p', 'Für diesen Schritt konnte keine typisierte Gleichheitsverpflichtung erstellt werden.');
            }
            if (data.obligation) add(parent, 'p', 'Verpflichtung ' + data.obligation.contentHash + ' · Annahmen '
                + (data.obligationAssumptions.join(', ') || 'keine'));
            if (data.verification) add(parent, 'p', 'Backend ' + data.verification.backendId + ' · ' + data.verification.resultHash);
        }
        if (data.supplementalGuardReview) {
            add(parent, 'h4', 'Ergänzender Prüfkontext');
            reviewPremises(parent, 'run', 'Ursprüngliche Run-Prämissen', data.supplementalGuardReview.runPremises);
            reviewPremises(parent, 'supplemental', 'Zusätzliche Prüfprämissen', data.supplementalGuardReview.reviewPremises);
            guards(parent, [data.supplementalGuardReview]);
        }
        const more = add(parent, 'details');
        add(more, 'summary', 'Vollständigen Beleg mit Provenienz ansehen');
        add(more, 'pre', raw);
        const url = '/api/discovery-runs/' + data.runId.slice(7) + '/candidate-evidence/' + data.contentHash.slice(7);
        const reopen = add(more, 'a', 'Gespeicherten Originalbeleg erneut prüfen und öffnen');
        reopen.href = url;
        button(more, 'Beleg als JSON herunterladen', () => {
            const link = document.createElement('a');
            const url = URL.createObjectURL(new Blob([raw], {type: 'application/json'}));
            link.href = url;
            link.download = 'occurrence-' + data.contentHash.slice(7) + '.json';
            link.click();
            setTimeout(() => URL.revokeObjectURL(url), 1000);
        });
    }
    function reviewHttpError(status, raw) {
        let message = 'HTTP ' + status;
        try {
            const error = JSON.parse(raw);
            if (typeof error?.code === 'string' && error.code) message += ' · ' + error.code;
            if (typeof error?.message === 'string' && error.message && error.message !== error.code) message += ' · ' + error.message;
        } catch {
            // A proxy or an unavailable backend may return non-JSON. Preserve the HTTP status.
        }
        return new Error(message);
    }
    function render(host, active, artifact, selection, select) {
        const panel = add(host, 'section');
        panel.id = 'candidateOccurrenceReview';
        panel.tabIndex = -1;
        const heading = add(panel, 'h3', 'Ausgewähltes Vorkommen prüfen');
        heading.id = 'candidateOccurrenceReviewHeading';
        panel.setAttribute('aria-labelledby', heading.id);
        add(panel, 'p', 'Eine neue Prüfung verwendet den gespeicherten Schritt und die gebundene Regelrevision.');
        const navigation = add(panel, 'div');
        navigation.className = 'native-replay-controls';
        navigation.setAttribute('role', 'group');
        navigation.setAttribute('aria-label', 'Ansicht des ausgewählten Vorkommens');
        // The dossier is a navigation destination, not a request for new evidence.
        for (const [role, label] of Object.entries({CANDIDATE_DOSSIERS: 'Kandidatendossier', ...labels})) {
            const control = button(navigation, label, () => {
                select(selection.candidateId, String(selection.edge), role, selection.generation);
                document.querySelector('#candidateOccurrenceReview button[data-review-role="' + role + '"]')?.focus();
            });
            control.dataset.reviewRole = role;
            control.setAttribute('aria-pressed', String(active.role === role));
        }
        if (!Object.hasOwn(labels, active.role) || !active.edge) return;
        const status = add(panel, 'p', 'Quellgebundenen Prüfbeleg laden …');
        status.setAttribute('role', 'status');
        status.setAttribute('aria-atomic', 'true');
        const body = add(panel, 'div');
        body.id = 'candidateOccurrenceReviewResult';
        let epoch = 0;
        async function review(guard = '', premises = []) {
            const token = ++epoch;
            status.textContent = 'Quellgebundenen Prüfbeleg laden …';
            body.setAttribute('aria-busy', 'true');
            body.replaceChildren();
            try {
                const response = await fetch('/api/discovery-runs/' + active.digest + '/candidate-evidence', {method: 'POST',
                    headers: {'Content-Type': 'application/json'}, body: JSON.stringify({candidateId: selection.candidateId, edge: selection.edge, guard, premises})});
                const raw = await response.text();
                if (token !== epoch || !panel.isConnected) return;
                if (!response.ok) throw reviewHttpError(response.status, raw);
                const data = window.RegelsucheCandidateDossierState.acceptReview(active.workspace, artifact, selection, JSON.parse(raw), response, guard, premises);
                add(body, 'p', 'Prüfbeleg ' + data.contentHash);
                show(body, data, active.role, raw);
                body.setAttribute('aria-busy', 'false');
                // Announce the actual outcome, not a long opaque content identifier.
                let result = 'Quellgebundener Prüfbeleg geladen';
                if (data.supplementalGuardReview) {
                    const guardResult = data.supplementalGuardReview;
                    result = 'Zusätzlicher Annahmekontext · ' + guardResult.result + (guardResult.conflicting ? ' · Konflikt' : '');
                } else if (active.role === 'RULE_RADAR') result = 'Regelradar · ' + data.radarStatus;
                else if (active.role === 'PROOF_OBLIGATIONS') result = 'Gleichheitsprüfung · ' + data.verificationStatus;
                status.textContent = result;
            } catch (error) {
                if (token === epoch && panel.isConnected) {
                    body.replaceChildren();
                    body.setAttribute('aria-busy', 'false');
                    status.textContent = 'Prüfung fehlgeschlagen · ' + error.message;
                }
            }
        }
        review();
        if (active.role !== 'RULE_RADAR') return;
        const extra = add(panel, 'details');
        add(extra, 'summary', 'Zusätzlichen Annahmekontext untersuchen');
        add(extra, 'p', 'Der zusätzliche Kontext gilt nur für diese Guard-Abfrage. Die Gleichheitsprüfung verwendet die ursprünglichen Voraussetzungen.');
        const form = add(extra, 'form');
        const guard = add(add(form, 'label', 'Zu prüfende Voraussetzung '), 'input');
        guard.required = true;
        guard.maxLength = 128;
        guard.placeholder = 'x != 0';
        const premises = add(add(form, 'label', 'Prämissen · eine je Zeile '), 'textarea');
        premises.maxLength = 1032;
        const submit = add(form, 'button', 'Voraussetzung prüfen');
        submit.type = 'submit';
        form.addEventListener('submit', event => {
            event.preventDefault();
            review(guard.value, premises.value.split(/\r?\n/).map(s => s.trim()).filter(Boolean));
        });
    }
    window.RegelsucheOccurrenceReview = Object.freeze({render});
})();

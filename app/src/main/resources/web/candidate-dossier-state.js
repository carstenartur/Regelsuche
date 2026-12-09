/* One authoritative correlation adapter for the retained #663 scenario DTO. */
(() => {
    'use strict';
    const SCHEMA = 'regelsuche.target-free-sympy-bridge-discovery/v1';
    const SEARCH = 'regelsuche.target-free-representation-search/v1';
    const NATIVE = 'regelsuche.target-free-search-execution/v1';
    const supports = schema => schema === SCHEMA || schema === NATIVE;
    const fail = (message) => { throw new Error(message); };
    const freeze = (value) => {
        if (value && typeof value === 'object' && !Object.isFrozen(value)) {
            Object.values(value).forEach(freeze); Object.freeze(value);
        }
        return value;
    };
    function decode(workspace, reply) {
        const reference = workspace.artifacts.find(a => a.role === 'CANDIDATE_DOSSIERS');
        if (reference.status !== 'AVAILABLE' || !supports(reference.artifactSchema)) fail('Dossier nicht verfügbar oder Schema nicht unterstützt');
        const artifact = window.RegelsucheRunWorkspace.parseExactJson(reply.raw), data = artifact.content;
        if (reply.runId !== workspace.runId || artifact.contentHash !== reference.targetContentHash
            || reply.etag !== '"' + artifact.contentHash.slice(7) + '"') fail('Dossier-Antwort gehört zu einem anderen Run oder Artefakt');
        if (reference.artifactSchema === NATIVE) return decodeNative(workspace, artifact);
        if (!data || data.schema !== SCHEMA || !data.search || data.search.schema !== SEARCH
            || !data.freeze || !data.discoveredBridge || !data.classification || !data.followOnExecution) fail('Nicht unterstützter Dossier-Vertrag');
        if (data.search.sourceExpression !== workspace.input.displayText
            || data.freeze.enabledBoundaryHash !== workspace.plan.informationBoundaryHash
            || data.freeze.enabledCatalogHash !== workspace.plan.knownStructureCatalogHash
            || data.search.ruleInventoryHash !== workspace.plan.ruleInventoryHash) fail('Dossier und Run-Kontext stimmen nicht überein');
        for (const role of ['SEARCH_GRAPH', 'REPRESENTATION_CANDIDATES', 'PROGRESS_LEDGER']) {
            const bound = workspace.artifacts.find(a => a.role === role);
            if (!bound || bound.status !== 'AVAILABLE' || bound.artifactSchema !== SEARCH
                || bound.targetContentHash !== data.searchContentHash) fail('Ungebundener Suchbeleg: ' + role);
        }
        if (!Array.isArray(data.search.states) || !data.search.states.length || !Array.isArray(data.search.transitions)
            || new Set(data.search.states.map(s => s.stateHash)).size !== data.search.states.length
            || !data.search.states.some(s => s.stateHash === data.discoveredBridge.stateHash && s.depth > 0)) fail('Kandidaten oder Graphbelege fehlen');
        return freeze(artifact);
    }
    function decodeNative(workspace, artifact) {
        const data = artifact.content;
        if (!data || data.schema !== NATIVE || data.goalStatus !== 'UNTARGETED' || data.bestDistance !== -1
            || data.stageAssessment !== 'NOT_EVALUATED' || JSON.stringify(data.input) !== JSON.stringify(workspace.input)
            || JSON.stringify(data.plan) !== JSON.stringify(workspace.plan) || JSON.stringify(data.revisions) !== JSON.stringify(workspace.revisions)
            || workspace.outcome.canonicalWorkLedgerHash !== artifact.contentHash
            || !Array.isArray(data.states) || !data.states.length || !Array.isArray(data.generations)
            || !Array.isArray(data.transitions) || !Array.isArray(data.events) || !data.events.length
            || data.metrics?.exploredStates !== data.states.length || data.work?.generatedTransformations !== data.generations.length
            || new Set(data.states.map(s => s.stateId)).size !== data.states.length) fail('Unvollständiger oder fremder nativer Suchbeleg');
        for (const role of ['SEARCH_GRAPH', 'REPRESENTATION_CANDIDATES', 'PROGRESS_LEDGER', 'PATH_REPLAY']) {
            const bound = workspace.artifacts.find(a => a.role === role);
            if (!bound || bound.status !== 'AVAILABLE' || bound.artifactSchema !== NATIVE
                || bound.targetContentHash !== artifact.contentHash) fail('Ungebundener nativer Suchbeleg: ' + role);
        }
        data.states.forEach(state => {
            if (!/^sha256:[0-9a-f]{64}$/.test(state.stateId) || typeof state.canonicalStateJson !== 'string'
                || !Array.isArray(state.generationSequences)) fail('Ungültige native Zustandsidentität');
            const value = window.RegelsucheRunWorkspace.parseExactJson(state.canonicalStateJson);
            // v1 is historical observation only; executable replay admission remains server-side.
            const supportedScore = value.schema === 'regelsuche.search-state-replay/v1'
                ? value.scoringRevision === undefined
                : value.schema === 'regelsuche.search-state-replay/v2'
                    && value.scoringRevision === 'regelsuche.expression-score/v2';
            if (!supportedScore || !value.executionRetained
                || value.depth !== state.generationSequences.length || value.path?.[0] !== workspace.input.displayText
                || state.generationSequences.some(i => !Number.isInteger(i) || !data.generations[i] || data.generations[i].sequence !== i)) {
                fail('Native Zustandslinie ist nicht an ihre Erzeugungen gebunden');
            }
        });
        return freeze(artifact);
    }
    function capabilityChange(data, source, candidate, bridge) {
        if (!bridge) return null;
        const follow = data.followOnExecution;
        const executed = data.classification.verifiedUnlocks.includes(bridge.consequenceId)
            && follow.formationTargetRulePresent === false && follow.disabledTargetRulePresent === false
            && follow.enabledTargetRulePresent === true && follow.formationTargetSuccessors.length === 0
            && follow.disabledTargetSuccessors.length === 0 && follow.enabledTargetSuccessors.length > 0;
        return {executed, consequence: bridge.consequenceId,
            tokenDelta: candidate.metrics.tokenCount - source.metrics.tokenCount};
    }

    function selection(artifact, candidateId, edge = '', generation = '') {
        if (artifact.content.schema === NATIVE) {
            const data = artifact.content, candidate = data.states.find(s => s.stateId === candidateId);
            if (!candidate) fail('Kandidat ist nicht in diesem Run enthalten. Auswahl bleibt unverändert.');
            const edges = data.transitions.filter(t => t.toStateId === candidateId);
            const samePath = (left, right) => left.length === right.length && left.every((value, index) => value === right[index]);
            const replaySteps = candidate.generationSequences.map((sequence, index, path) => {
                const source = data.states.filter(s => samePath(s.generationSequences, path.slice(0, index)));
                const target = data.states.filter(s => samePath(s.generationSequences, path.slice(0, index + 1)));
                if (source.length !== 1 || target.length !== 1) fail('Replay-Pfad besitzt keinen eindeutigen gespeicherten Zustand.');
                const transitions = data.transitions.filter(t => t.generationSequence === sequence
                    && t.fromStateId === source[0].stateId && t.toStateId === target[0].stateId);
                if (transitions.length !== 1) fail('Replay-Schritt besitzt keine eindeutige gespeicherte Graphkante.');
                return {position: index + 1, generation: data.generations[sequence], edge: transitions[0], sourceState: source[0]};
            });
            let selectedReplay = null, selectedEdge = null;
            if (generation !== '') {
                if (typeof generation !== 'string' || !/^(0|[1-9][0-9]*)$/.test(generation)) fail('Ungültige Replay-Generierung.');
                selectedReplay = replaySteps.find(step => String(step.generation.sequence) === generation);
                if (!selectedReplay) fail('Replay-Generierung gehört nicht zum Pfad des ausgewählten Kandidaten.');
                selectedEdge = selectedReplay.edge;
                if (edge && String(selectedEdge.sequence) !== edge) fail('Graphkante und Replay-Generierung widersprechen sich.');
            } else {
                // Old links without generation still select only an incoming edge of the end candidate.
                selectedEdge = edge ? edges.find(t => String(t.sequence) === edge) : null;
                if (edge && !selectedEdge) fail('Graphkante gehört nicht zum ausgewählten Kandidaten.');
            }
            // One bound step serves graph, occurrence review and the original guard.
            // An explicit edge must never fall back to a different replay step.
            const reviewStep = selectedEdge ? replaySteps.find(step => step.edge === selectedEdge) : replaySteps.at(-1);
            if (selectedEdge && !reviewStep) fail('Graphkante gehört nicht zum gespeicherten Replay-Pfad.');
            const observation = window.RegelsucheRunWorkspace.parseExactJson(candidate.canonicalStateJson);
            return freeze({native: true, candidate, observation, edges, selectedEdge, reviewStep: reviewStep || null,
                generations: candidate.generationSequences.map(i => data.generations[i]), replaySteps, selectedReplay,
                previousReplay: selectedReplay ? replaySteps[selectedReplay.position - 2] || null : null,
                nextReplay: selectedReplay ? replaySteps[selectedReplay.position] || null : null});
        }
        if (generation !== '') fail('Dieses Dossier speichert keine adressierbaren Replay-Generierungen.');
        const data = artifact.content, search = data.search;
        const candidate = search.states.find(s => s.stateHash === candidateId && s.depth > 0);
        if (!candidate) fail('Kandidat ist nicht in diesem Run enthalten. Auswahl bleibt unverändert.');
        const edges = search.transitions.filter(t => t.toStateHash === candidateId);
        const selectedEdge = edge ? edges.find(t => String(t.sequence) === edge) : null;
        if (edge && !selectedEdge) fail('Graphkante gehört nicht zum ausgewählten Kandidaten.');
        const source = search.states[0];
        const bridge = data.discoveredBridge.stateHash === candidateId ? data.discoveredBridge : null;
        const reviewEdge = selectedEdge || edges.find(e => e.fromStateHash === candidate.parentStateHash
            && e.applicationKey === candidate.incomingApplicationKey);
        const reviewSource = reviewEdge && search.states.find(s => s.stateHash === reviewEdge.fromStateHash);
        if (reviewEdge && (!reviewSource || typeof reviewSource.expression !== 'string')) fail('Quellzustand der Graphkante fehlt.');
        return freeze({candidate, source, edges, selectedEdge, bridge, reviewEdge, reviewSource,
            capabilityChange: capabilityChange(data, source, candidate, bridge)});
    }
    function occurrenceSelection(selected) {
        if (selected.native) {
            const step = selected.reviewStep;
            return step && {candidateId: selected.candidate.stateId, edge: step.edge.sequence,
                generation: String(step.generation.sequence), rule: step.generation.ruleId, source: step.generation.sourceExpression,
                target: step.generation.transformedExpression, application: step.generation.applicationKey,
                occurrence: step.generation.occurrencePath, subtreeBefore: step.generation.sourceOccurrenceExpression,
                subtreeAfter: step.generation.transformedOccurrenceExpression};
        }
        const step = selected.reviewEdge;
        return step && {candidateId: selected.candidate.stateHash, edge: step.sequence, generation: '',
            rule: step.ruleId, source: selected.reviewSource.expression, target: step.transformedExpression, application: step.applicationKey};
    }
    function originalGuard(run, artifact, selected) {
        const receipts = artifact.content.originalGuardReceipts;
        if (!Array.isArray(receipts)) return {status: 'NOT_RETAINED'};
        const step = selected.reviewStep;
        if (!step) return {status: 'NO_STEP'};
        const matches = receipts.filter(receipt => receipt.generationSequence === step.generation.sequence);
        if (!matches.length) return {status: 'NOT_RECORDED'};
        const receipt = matches[0];
        if (matches.length !== 1 || receipt.generationExecutionHash !== step.generation.executionHash
                || receipt.parentExecutionHash !== step.sourceState.executionHash
                || JSON.stringify(receipt.initialPremises) !== JSON.stringify(run.input.assumptions)) {
            return {status: 'INVALID_BINDING'};
        }
        return freeze({status: 'ORIGINAL_SEARCH', step, receipt});
    }
    const sameList = (actual, expected) => Array.isArray(actual) && actual.length === expected.length
        && actual.every((value, index) => value === expected[index]);
    function acceptReview(run, artifact, selection, data, response, guard = '', premises = []) {
        if (data.schema !== 'regelsuche.retained-candidate-occurrence-review/v1' || data.runId !== run.runId
                || response.headers.get('X-Regelsuche-Run-Id') !== run.runId || data.candidateId !== selection.candidateId
                || data.artifactHash !== artifact.contentHash || data.edgeSequence !== selection.edge
                || data.selectedStep.rule !== selection.rule || data.selectedStep.application !== selection.application
                || data.selectedStep.target !== selection.target || typeof selection.source !== 'string' || data.selectedStep.source !== selection.source
                || data.ruleInventoryHash !== run.plan.ruleInventoryHash || data.informationBoundaryHash !== run.plan.informationBoundaryHash
                || !/^sha256:[a-f0-9]{64}$/.test(data.contentHash) || response.headers.get('ETag') !== '"' + data.contentHash.slice(7) + '"') {
            fail('Prüfbeleg gehört nicht zur ausgewählten Ausführung.');
        }
        // Native replay has an exact archived occurrence, not merely an expression pair.
        if (artifact.content.schema === NATIVE && (!Array.isArray(selection.occurrence)
                || !sameList(data.occurrence, selection.occurrence) || !sameList(data.selectedStep.path, selection.occurrence)
                || typeof selection.subtreeBefore !== 'string' || typeof selection.subtreeAfter !== 'string'
                || data.subtreeBefore !== selection.subtreeBefore || data.subtreeAfter !== selection.subtreeAfter)) {
            fail('Prüfbeleg gehört nicht zum ausgewählten Vorkommen.');
        }
        const context = data.supplementalGuardReview;
        if (!sameList(data.selectedStep.premises, run.input.assumptions)
            || (guard === '' ? context !== undefined : !context || context.requirement !== guard
                || !sameList(context.runPremises, run.input.assumptions) || !sameList(context.reviewPremises, premises))) {
            fail('Prüfbeleg gehört nicht zum angeforderten Annahmekontext.');
        }
        return freeze(data);
    }
    function createStore(load, changed = () => {}) {
        let generation = 0, current = freeze({status: 'EMPTY', runId: '', artifact: null, error: ''});
        const publish = value => { current = freeze(value); changed(current); };
        return Object.freeze({
            state: () => current,
            clear: () => { generation++; publish({status: 'EMPTY', runId: '', artifact: null, error: ''}); },
            open: async (workspace, importArtifact) => {
                const token = ++generation;
                publish({status: 'LOADING', runId: workspace.runId, artifact: null, error: ''});
                try {
                    const reply = await (importArtifact ? importArtifact() : load(workspace));
                    if (generation !== token) return;
                    publish({status: 'READY', runId: workspace.runId, artifact: decode(workspace, reply), error: ''});
                } catch (error) {
                    if (generation !== token) return;
                    const missing = !importArtifact && error?.httpStatus === 404 && error.code === 'DOSSIER_NOT_RETAINED';
                    publish({status: missing ? 'NOT_RETAINED' : 'ERROR', runId: workspace.runId, artifact: null,
                        error: missing ? '' : error?.message || String(error)});
                }
            }
        });
    }
    window.RegelsucheCandidateDossierState = Object.freeze({schema: SCHEMA, nativeSchema: NATIVE, supports, decode, selection, occurrenceSelection, originalGuard, acceptReview, createStore});
})();

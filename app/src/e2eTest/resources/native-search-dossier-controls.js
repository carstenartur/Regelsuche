/* Uses a freshly executed public native run, never a invented ordered application-key set. */
window.nativeSearchDossierControls = async function (run, artifact) {
    const api = window.RegelsucheCandidateDossierState;
    const check = (condition, message) => { if (!condition) throw new Error(message); };
    const reject = (call, message) => { let rejected = false; try { call(); } catch (_) { rejected = true; } check(rejected, message); };
    const reply = {raw: JSON.stringify(artifact), runId: run.runId, etag: '"' + artifact.contentHash.slice(7) + '"'};
    const decoded = api.decode(run, reply);
    const candidate = decoded.content.states.find(state => state.generationSequences.length > 0);
    const selected = api.selection(decoded, candidate.stateId);
    check(selected.native && selected.candidate.stateId === candidate.stateId, 'native candidate selection lost its identity');
    check(selected.generations.length === candidate.generationSequences.length, 'ordered execution lost actual generation links');
    check(selected.observation.applicationKeys.every((value, index, values) => index === 0 || values[index - 1] < value), 'application keys are not a canonical set');
    check(selected.observation.schema === 'regelsuche.search-state-replay/v2'
        && selected.observation.scoringRevision === 'regelsuche.expression-score/v2', 'native producer omitted scoring revision');
    const changedReplay = change => {
        const altered = JSON.parse(JSON.stringify(artifact));
        altered.content.states.forEach(state => {
            const value = window.RegelsucheRunWorkspace.parseExactJson(state.canonicalStateJson);
            change(value); state.canonicalStateJson = JSON.stringify(value);
        });
        return {...reply, raw: JSON.stringify(altered)};
    };
    for (const revision of [undefined, null, 3, true, [], {}, '', 'unknown/v1']) {
        reject(() => api.decode(run, changedReplay(value => { value.scoringRevision = revision; })),
            'missing, malformed or incompatible current scoring revision accepted');
    }
    reject(() => api.decode(run, changedReplay(value => { value.schema = 'regelsuche.search-state-replay/v9'; })),
        'unknown state replay schema accepted');
    const historical = api.decode(run, changedReplay(value => {
        value.schema = 'regelsuche.search-state-replay/v1'; delete value.scoringRevision;
    }));
    check(api.selection(historical, candidate.stateId).observation.scoringRevision === undefined,
        'historical observation was relabelled with a current score');
    const edge = selected.edges[0];
    check(api.selection(decoded, candidate.stateId, String(edge.sequence)).selectedEdge === edge, 'graph selection substituted another edge');
    const selectionStore = window.RegelsucheRunWorkspace.createStore(async () => ({raw: JSON.stringify(run), etag: '"' + run.runId.slice(7) + '"'}));
    await selectionStore.open(run.runId.slice(7));
    selectionStore.selectCandidate(candidate.stateId, String(edge.sequence));
    check(selectionStore.state().role === 'SEARCH_GRAPH', 'graph selection did not reach the existing run consumer');
    check(Object.isFrozen(selected.generations), 'source occurrences remained mutable');
    check(decoded.content.goalStatus === 'UNTARGETED' && decoded.content.stageAssessment === 'NOT_EVALUATED', 'native status or missing stage evidence changed');
    reject(() => api.selection(decoded, 'sha256:' + 'f'.repeat(64)), 'unknown candidate accepted');
    reject(() => api.selection(decoded, candidate.stateId, '999999'), 'foreign edge accepted');
    reject(() => api.decode(run, {...reply, runId: 'sha256:' + 'f'.repeat(64)}), 'foreign run accepted');
    const altered = JSON.parse(JSON.stringify(artifact)); altered.content.input.displayText = 'unbound source';
    reject(() => api.decode(run, {...reply, raw: JSON.stringify(altered)}), 'source mismatch accepted');
    // A correlation-only fixture, not a proof or a server receipt.
    const nestedCandidate = decoded.content.states.find(state => state.generationSequences.length > 0
        && decoded.content.generations[state.generationSequences.at(-1)].occurrencePath.length > 0);
    check(nestedCandidate, 'public fixture must retain a non-root occurrence');
    const occurrence = api.occurrenceSelection(api.selection(decoded, nestedCandidate.stateId));
    check(occurrence.occurrence.length > 0 && occurrence.occurrence.every(Number.isInteger),
        'index-type control needs a nonempty integer occurrence');
    const hash = 'sha256:' + 'a'.repeat(64);
    const headers = {get: name => name === 'ETag' ? '"' + hash.slice(7) + '"' : run.runId};
    const receipt = {schema: 'regelsuche.retained-candidate-occurrence-review/v1',
        runId: run.runId, candidateId: occurrence.candidateId, artifactHash: decoded.contentHash,
        edgeSequence: occurrence.edge, selectedStep: {rule: occurrence.rule, application: occurrence.application,
            source: occurrence.source, target: occurrence.target, premises: run.input.assumptions, path: occurrence.occurrence},
        occurrence: occurrence.occurrence, subtreeBefore: occurrence.subtreeBefore, subtreeAfter: occurrence.subtreeAfter,
        ruleInventoryHash: run.plan.ruleInventoryHash, informationBoundaryHash: run.plan.informationBoundaryHash,
        contentHash: hash};
    const accept = (data, guard = '', premises = []) =>
        api.acceptReview(run, decoded, occurrence, data, {headers}, guard, premises);
    check(accept(receipt) === receipt, 'ordinary receipt no longer accepted');
    const foreignOccurrence = [...occurrence.occurrence, 0];
    for (const [field, value] of [['occurrence', foreignOccurrence], ['occurrence', undefined],
            ['occurrence', occurrence.occurrence.map(String)],
            ['subtreeBefore', 'foreign subtree'], ['subtreeBefore', undefined],
            ['subtreeAfter', 'foreign replacement'], ['subtreeAfter', undefined]]) {
        reject(() => accept({...receipt, [field]: value}), 'unbound native ' + field + ' accepted');
    }
    reject(() => accept({...receipt, selectedStep: {...receipt.selectedStep, path: foreignOccurrence}}),
        'different step occurrence accepted');
    reject(() => accept({...receipt, selectedStep: {...receipt.selectedStep, path: undefined}}),
        'missing step occurrence accepted');
    reject(() => accept({...receipt, selectedStep: {...receipt.selectedStep, path: occurrence.occurrence.map(String)}}),
        'string step occurrence indices accepted');
    const context = {requirement: 'x != 0', runPremises: run.input.assumptions, reviewPremises: ['x > 0']};
    const supplemental = {...receipt, supplementalGuardReview: context};
    check(accept(supplemental, context.requirement, context.reviewPremises) === supplemental,
        'exact supplemental context rejected');
    reject(() => accept(supplemental), 'unexpected supplemental context accepted');
    reject(() => accept(receipt, context.requirement, context.reviewPremises), 'missing supplemental context accepted');
    reject(() => accept(supplemental, 'x == 0', context.reviewPremises), 'different guard accepted');
    reject(() => accept(supplemental, context.requirement, ['x < 0']), 'different review premises accepted');
    reject(() => accept({...supplemental, supplementalGuardReview: {...context, runPremises: [...run.input.assumptions, 'foreign']}},
        context.requirement, context.reviewPremises), 'different historical context accepted');
    reject(() => accept({...receipt, selectedStep: {...receipt.selectedStep, premises: [...run.input.assumptions, 'foreign']}}),
        'different step premises accepted');
    let finish;
    const store = api.createStore(() => new Promise(resolve => { finish = resolve; }));
    const slow = store.open(run);
    await store.open(run, async () => reply);
    const current = store.state(); finish({...reply, runId: 'sha256:' + 'f'.repeat(64)}); await slow;
    check(store.state() === current, 'late native artifact overwrote current selection');
    return 'native trace, occurrence, graph/replay and stale-response controls passed';
};

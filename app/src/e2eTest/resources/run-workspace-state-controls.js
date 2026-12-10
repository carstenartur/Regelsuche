/* Run in the checkout-owned Java Playwright suite; no Node build dependency. */
window.runWorkspaceStateControls = async function (sample) {
    const api = window.RegelsucheRunWorkspace;
    const check = (condition, message) => { if (!condition) throw new Error(message); };
    check(api && typeof api.createStore === 'function', 'Retained run state controller is missing');
    const first = sample.runId.slice(7);
    const second = (first[0] === 'a' ? 'b' : 'a') + first.slice(1);
    const fixture = (digest) => JSON.stringify({...sample, runId: 'sha256:' + digest, contentHash: 'sha256:' + digest});
    const reply = (digest) => ({raw: fixture(digest), etag: '"' + digest + '"'});
    const pending = new Map();
    const snapshots = [];
    const store = api.createStore((digest) => new Promise((resolve, reject) => pending.set(digest, {resolve, reject})),
        (state) => snapshots.push(state));
    const slow = store.open(first, 'SEARCH_GRAPH');
    const fast = store.open(second, 'PATH_REPLAY');
    pending.get(second).resolve(reply(second));
    await fast;
    const selected = store.state();
    check(selected.status === 'READY' && selected.workspace.runId === 'sha256:' + second, 'newer run did not load');
    check(selected.role === 'PATH_REPLAY', 'artifact selection was lost');
    check(Object.isFrozen(selected) && Object.isFrozen(selected.workspace.artifacts), 'active state is mutable');
    pending.get(first).resolve(reply(first));
    await slow;
    check(store.state() === selected, 'late success overwrote the newer run');

    const lateFailure = store.open(first);
    store.clear();
    pending.get(first).reject(new Error('delayed network error'));
    await lateFailure;
    check(store.state().status === 'EMPTY', 'late failure overwrote a cleared selection');

    const bad = api.createStore(async () => reply(second), () => {});
    await bad.open(first);
    check(bad.state().status === 'ERROR' && !bad.state().workspace, 'foreign run was accepted');
    const tag = api.createStore(async () => ({...reply(first), etag: '"' + second + '"'}), () => {});
    await tag.open(first);
    check(tag.state().status === 'ERROR', 'foreign ETag was accepted');

    let calls = 0;
    const invalid = api.createStore(async () => { calls++; return reply(first); }, () => {});
    await invalid.open('../global-state');
    check(calls === 0 && invalid.state().status === 'ERROR', 'invalid digest reached the transport');
    await invalid.open(first, 'UNBOUND_ROLE');
    check(calls === 0 && invalid.state().status === 'ERROR', 'unbound selection reached the transport');

    const raw = '{"seed":9223372036854775807,"work":9007199254740993,"small":42,"negative":-9223372036854775808,"text":"9223372036854775807 \\\" quoted"}';
    const exact = api.parseExactJson(raw);
    check(exact.seed === '9223372036854775807' && exact.work === '9007199254740993', 'large positive long was rounded');
    check(exact.negative === '-9223372036854775808' && exact.small === 42, 'long signs or small values changed');
    check(exact.text === '9223372036854775807 " quoted', 'quoted text changed');
    check(api.remainingWork('9223372036854775807', '9223372036854775806') === '1', 'work subtraction lost precision');

    const budgetState = async (configuredWork, consumedWork) => {
        const outcome = {...sample.outcome, state: 'BUDGET_EXHAUSTED', terminalReason: 'CAP', configuredWork, consumedWork};
        const reply = {raw: JSON.stringify({...sample, outcome}), etag: '"' + first + '"'};
        const budgetStore = api.createStore(async () => reply, () => {});
        await budgetStore.open(first);
        return budgetStore.state().status;
    };
    check(await budgetState('9223372036854775807', '9223372036854775807') === 'READY', 'exactly exhausted long rejected');
    check(await budgetState(10, 9) === 'ERROR', 'positive remainder accepted as exhausted');
    check(await budgetState(0, 0) === 'ERROR', 'zero allowance accepted as exhausted');

    // Matching run/ETag identifiers cannot turn non-scalar JSON into Java long fields.
    for (const [field, number] of [['deterministicSeed', 42], ['configuredWork', 10], ['consumedWork', 10]]) {
        for (const malformed of [[number], [String(number)], [[number]], {value: number}, true, null,
                number + 0.5, '9223372036854775808', '1e1']) {
            const plan = {...sample.plan, deterministicSeed: 42};
            const outcome = {...sample.outcome, state: 'BUDGET_EXHAUSTED', terminalReason: 'CAP',
                configuredWork: 10, consumedWork: 10};
            (field === 'deterministicSeed' ? plan : outcome)[field] = malformed;
            const changed = api.createStore(async () => ({raw: JSON.stringify({...sample, plan, outcome}),
                etag: '"' + first + '"'}), () => {});
            await changed.open(first);
            const state = changed.state();
            check(state.status === 'ERROR' && state.workspace === null,
                field + ' accepted malformed long: ' + JSON.stringify(malformed));
        }
    }


    // Inspect the original number tokens, before JSON.parse can round a fractional
    // value to a safe integer or interpret exponent notation as a Java long.
    for (const [field, number] of [['deterministicSeed', 42], ['configuredWork', 10], ['consumedWork', 10]]) {
        for (const literal of [number + '.0', number + 'e0', number + '.0000000000000001']) {
            const plan = {...sample.plan, deterministicSeed: 42};
            const outcome = {...sample.outcome, state: 'BUDGET_EXHAUSTED', terminalReason: 'CAP',
                configuredWork: 10, consumedWork: 10};
            (field === 'deterministicSeed' ? plan : outcome)[field] = '__raw_long_token__';
            const raw = JSON.stringify({...sample, plan, outcome}).replace('"__raw_long_token__"', literal);
            const changed = api.createStore(async () => ({raw, etag: '"' + first + '"'}), () => {});
            await changed.open(first);
            check(changed.state().status === 'ERROR' && changed.state().workspace === null,
                field + ' accepted noncanonical long token: ' + literal);
        }
    }
    for (const invalid of ['{"value":09007199254740993}', '{"value":-09007199254740993}']) {
        let rejected = false;
        try { api.parseExactJson(invalid); } catch (error) { rejected = error instanceof SyntaxError; }
        check(rejected, 'large-number preservation repaired invalid JSON: ' + invalid);
    }
    const mixed = api.parseExactJson('{"large":9007199254740993,"decimal":0.25,"exponent":1e-3}');
    check(mixed.large === '9007199254740993' && mixed.decimal === 0.25 && mixed.exponent === 0.001,
        'generic parser changed valid decimal or exponent values');

    // The backend owns hash recomputation. The browser must still reject contradictory
    // provenance and artifact references instead of presenting them as valid run evidence.
    const parent = 'sha256:' + second;
    const cases = [
        ['unknown relation', (run) => { run.relation = 'FUTURE_RELATION'; }],
        ['root parent', (run) => { run.relation = 'ROOT'; run.parentRunId = parent; }],
        ['root parent plan', (run) => { run.relation = 'ROOT'; run.parentPlanHash = parent; }],
        ['root plan change', (run) => { run.relation = 'ROOT'; run.changedPlanParameter = 'deterministicSeed'; }],
        ['self parent', (run) => Object.assign(run, {relation: 'CONTINUATION', parentRunId: run.runId, parentPlanHash: parent, changedPlanParameter: ''})],
        ['missing parent plan', (run) => Object.assign(run, {relation: 'CONTINUATION', parentRunId: parent, parentPlanHash: '', changedPlanParameter: ''})],
        ['continuation plan change', (run) => Object.assign(run, {relation: 'CONTINUATION', parentRunId: parent, parentPlanHash: parent, changedPlanParameter: 'deterministicSeed'})],
        ['unknown duplicate parameter', (run) => Object.assign(run, {relation: 'DUPLICATED_ONE_PARAMETER', parentRunId: parent, parentPlanHash: parent, changedPlanParameter: 'unboundParameter'})],
        ['changed claim boundary', (run) => { run.claimBoundary = 'Mathematical truth confirmed'; }],
        ['missing revision', (run) => { run.revisions = {}; }],
        ['invalid commit SHA', (run) => { run.revisions.repositoryCommit = 'main'; }],
        ['empty application revision', (run) => { run.revisions.applicationRevision = ''; }],
        ['invalid revision hash', (run) => { run.revisions.contentHash = 'unknown'; }],
        ['invalid canonical input hash', (run) => { run.input.canonicalInputHash = 'unknown'; }],
        ['missing input hash', (run) => { delete run.input.contentHash; }],
        ['missing plan hash', (run) => { delete run.plan.contentHash; }],
        ['missing outcome hash', (run) => { delete run.outcome.contentHash; }],
        ['missing artifact hash', (run) => { delete run.artifacts[0].contentHash; }],
        ['available sentinel', (run) => Object.assign(run.artifacts[0], {status: 'AVAILABLE', artifactSchema: 'NOT_AVAILABLE', detail: ''})],
        ['available with unavailability reason', (run) => Object.assign(run.artifacts[0], {status: 'AVAILABLE', artifactSchema: 'fixture/v1', detail: 'FAILED'})],
        ['unavailable real schema', (run) => Object.assign(run.artifacts[0], {status: 'FAILED', artifactSchema: 'fixture/v1', detail: 'FAILED'})],
        ['unavailable without reason', (run) => Object.assign(run.artifacts[0], {status: 'NOT_PRODUCED', artifactSchema: 'NOT_AVAILABLE', detail: ''})]
    ];
    const provenanceControl = async (change) => {
        const run = JSON.parse(JSON.stringify(sample));
        Object.assign(run, {relation: 'ROOT', parentRunId: '', parentPlanHash: '', changedPlanParameter: ''});
        change(run);
        const changed = api.createStore(async () => ({raw: JSON.stringify(run), etag: '"' + first + '"'}), () => {});
        await changed.open(first);
        return changed.state();
    };
    for (const [label, change] of cases) {
        const state = await provenanceControl(change);
        check(state.status === 'ERROR' && state.workspace === null, 'invalid run provenance accepted: ' + label);
    }
    // These are DTO shape controls, not freshly hashed or replayed backend runs.
    // Java trim removes U+001C but retains NBSP and the U+2028/U+2029 line separators.
    // JavaScript trim does the opposite; $ can also match before a final line separator.
    const textControls = [
        ['application revision', (run, value) => { run.revisions.applicationRevision = value; }],
        ['available artifact schema', (run, value) => Object.assign(run.artifacts[0], {
            status: 'AVAILABLE', artifactSchema: value, detail: ''
        })],
        ['unavailable artifact detail', (run, value) => Object.assign(run.artifacts[0], {
            status: 'NOT_PRODUCED', artifactSchema: 'NOT_AVAILABLE', detail: value
        })]
    ];
    for (const [label, change] of textControls) {
        const rejected = await provenanceControl((run) => change(run, '\u001C'));
        check(rejected.status === 'ERROR' && rejected.workspace === null,
            'Java-trimmed empty text accepted: ' + label);
        for (const [unicodeLabel, value] of [['NBSP', '\u00A0'], ['U+2028', '\u2028'], ['U+2029', '\u2029']]) {
            const accepted = await provenanceControl((run) => change(run, value));
            check(accepted.status === 'READY', 'Java-valid ' + unicodeLabel + ' text rejected: ' + label);
        }
    }
    for (const relation of ['CONTINUATION', 'DUPLICATED_ONE_PARAMETER']) {
        const state = await provenanceControl((run) => {
            Object.assign(run, {relation, parentRunId: parent, parentPlanHash: parent,
                changedPlanParameter: relation === 'CONTINUATION' ? '' : 'deterministicSeed'});
            if (relation === 'DUPLICATED_ONE_PARAMETER') {
                Object.assign(run.outcome, {state: 'CREATED', terminalReason: 'NOT_STARTED', configuredWork: 0, consumedWork: 0});
                run.artifacts.forEach((artifact) => Object.assign(artifact, {
                    status: 'NOT_PRODUCED', artifactSchema: 'NOT_AVAILABLE', detail: 'NOT_PRODUCED_FOR_THIS_RUN'
                }));
            }
        });
        check(state.status === 'READY', 'valid derived run rejected: ' + relation);
    }

    const duplicate = {...sample, artifacts: [...sample.artifacts.slice(1), sample.artifacts[1]]};
    const roles = api.createStore(async () => ({raw: JSON.stringify(duplicate), etag: '"' + first + '"'}), () => {});
    await roles.open(first);
    check(roles.state().status === 'ERROR', 'duplicate/missing artifact role was accepted');

    const version = api.createStore(async () => ({raw: JSON.stringify({...sample, schema: 'future/v99'}), etag: '"' + first + '"'}), () => {});
    await version.open(first);
    check(version.state().status === 'ERROR', 'unknown workspace schema was accepted');
    const good = api.createStore(async () => reply(first), () => {});
    await good.open(first);
    const retained = good.state().raw;
    good.selectRole('PROOF_OBLIGATIONS');
    check(good.state().raw === retained && good.state().workspace.runId === sample.runId, 'role selection mutated retained evidence');
    check(good.state().role === 'PROOF_OBLIGATIONS', 'role selection was not published');
    return 'Retained run state, budget, identity and selection controls passed';
};

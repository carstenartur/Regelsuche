/* Immutable correlation for retained runs. The canonical Java HTTP repository
 * owns content-hash verification; the browser checks the requested identity,
 * transport binding and supported DTO before displaying its retained bytes. */
(() => {
    'use strict';
    const SCHEMA = 'regelsuche.representation-discovery-run-workspace/v1';
    const DIGEST = /^[0-9a-f]{64}$/;
    const HASH = /^sha256:[0-9a-f]{64}$/;
    const ROLES = Object.freeze(['SEARCH_GRAPH', 'REPRESENTATION_CANDIDATES',
        'CANDIDATE_DOSSIERS', 'PATH_REPLAY', 'RULE_RADAR', 'PROOF_OBLIGATIONS',
        'EXPORT_BUNDLE', 'PROGRESS_LEDGER']);
    const STATES = Object.freeze(['CREATED', 'RUNNING', 'COMPLETED',
        'BUDGET_EXHAUSTED', 'NO_RESULT', 'CANCELLED', 'FAILED', 'UNSUPPORTED']);
    const STATUSES = Object.freeze(['AVAILABLE', 'NOT_PRODUCED', 'UNSUPPORTED', 'FAILED']);
    const fail = (message) => { throw new Error(message); };
    const text = (value, name) => typeof value === 'string' ? value : fail('Ungültiges Feld: ' + name);
    // Java String.trim().isEmpty() removes only code units U+0000 through U+0020.
    const emptyAfterJavaTrim = (value) => !/[^\u0000-\u0020]/.test(value);
    const hash = (value, name) => HASH.test(text(value, name)) ? value : fail('Ungültiger Hash: ' + name);
    const freeze = (value) => {
        if (value && typeof value === 'object' && !Object.isFrozen(value)) {
            Object.values(value).forEach(freeze);
            Object.freeze(value);
        }
        return value;
    };

    function parseExactJson(raw, integerTokensOnly = false) {
        // Preserve all string tokens. Quote only integer tokens outside the
        // exact Number range; canonical Java long counters/seeds remain exact.
        const preserved = raw.replace(/"(?:\\.|[^"\\])*"|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?/g, (token) => {
            if (token.startsWith('"')) return token;
            const integral = /^-?\d+$/.test(token);
            if (integerTokensOnly && !integral) fail('Ungültiger numerischer Run-Token');
            if (integral && !Number.isSafeInteger(Number(token))) {
                return JSON.stringify(token);
            }
            return token;
        });
        // Quoting a large token must not repair malformed input (e.g. leading zeros).
        if (preserved !== raw) JSON.parse(raw);
        return JSON.parse(preserved);
    }

    function integer(value) {
        const valid = typeof value === 'number' ? Number.isSafeInteger(value)
            : typeof value === 'string' && /^-?\d+$/.test(value);
        if (!valid) fail('Ungültiger ganzzahliger Arbeitswert');
        const parsed = BigInt(value);
        if (parsed < -9223372036854775808n || parsed > 9223372036854775807n) {
            fail('Arbeitswert außerhalb des Java-long-Vertrags');
        }
        return parsed;
    }

    function remainingWork(configured, consumed) {
        const total = integer(configured), used = integer(consumed);
        if (used < 0n || total < used) fail('Inkonsistente Arbeitsabrechnung');
        return (total - used).toString();
    }

    function validateProvenance(workspace) {
        const {relation, parentRunId, parentPlanHash, changedPlanParameter, runId, revisions} = workspace;
        if (workspace.claimBoundary !== 'Immutable run correlation, artifact availability and reproduction '
                + 'evidence; not mathematical truth, proof, novelty, interestingness or search superiority.') {
            fail('Nicht unterstützte Aussagegrenze');
        }
        if (relation === 'ROOT') {
            if (parentRunId !== '' || parentPlanHash !== '' || changedPlanParameter !== '') {
                fail('Ursprungs-Run enthält Elternbelege');
            }
        } else {
            hash(parentRunId, 'parentRunId');
            hash(parentPlanHash, 'parentPlanHash');
            if (parentRunId === runId) fail('Ein Run kann nicht sein eigener Eltern-Run sein');
            if (relation === 'CONTINUATION') {
                if (changedPlanParameter !== '') fail('Fortsetzung darf keinen Planwechsel behaupten');
            } else if (relation === 'DUPLICATED_ONE_PARAMETER') {
                const parameters = ['informationTrack', 'informationBoundaryHash', 'ruleInventoryHash',
                    'knowledgePackSelectionHash', 'knownStructureCatalogHash', 'searchStrategyId',
                    'searchProfileId', 'objectiveId', 'budgetHash', 'deterministicSeed', 'backendIdentities'];
                if (!parameters.includes(changedPlanParameter)) fail('Unbekannter geänderter Planparameter');
            } else fail('Nicht unterstützte Run-Beziehung');
        }
        if (!/^[0-9a-f]{40}$/.test(text(revisions.repositoryCommit, 'repositoryCommit'))
                || emptyAfterJavaTrim(text(revisions.applicationRevision, 'applicationRevision'))) {
            fail('Ungültige Quellrevision');
        }
        hash(revisions.contentHash, 'revision.contentHash');
    }

    function validateArtifactReference(item) {
        if (!ROLES.includes(item.role) || !STATUSES.includes(item.status)) fail('Nicht unterstützte Artefaktrolle oder Status');
        const schema = text(item.artifactSchema, 'artifactSchema');
        const detail = text(item.detail, 'detail');
        const available = item.status === 'AVAILABLE';
        if (available ? emptyAfterJavaTrim(schema) || schema === 'NOT_AVAILABLE' || detail !== ''
            : schema !== 'NOT_AVAILABLE' || emptyAfterJavaTrim(detail)) {
            fail('Widersprüchliche Artefaktverfügbarkeit');
        }
        hash(item.targetContentHash, 'targetContentHash');
        hash(item.contentHash, 'artifact.contentHash');
    }

    function decode(reply, expectedDigest) {
        if (!reply || typeof reply.raw !== 'string') fail('Run-Dokument fehlt');
        // The canonical workspace record and its nested records contain only long numbers.
        const workspace = parseExactJson(reply.raw, true);
        if (!workspace || workspace.schema !== SCHEMA) fail('Nicht unterstütztes Run-Schema');
        const runId = hash(workspace.runId, 'runId');
        const digest = runId.slice(7);
        if (expectedDigest && digest !== expectedDigest) fail('Antwort gehört zu einem anderen Run');
        if (workspace.contentHash !== runId || reply.etag !== '"' + digest + '"') {
            fail('Run-ID, Manifest und ETag stimmen nicht überein');
        }
        const input = workspace.input, plan = workspace.plan, outcome = workspace.outcome;
        if (!input || !plan || !outcome || !workspace.revisions) fail('Run-Vertrag ist unvollständig');
        validateProvenance(workspace);
        ['domainId', 'inputSchema', 'displayText'].forEach((key) => text(input[key], key));
        ['canonicalInputHash', 'contentHash'].forEach((key) => hash(input[key], key));
        if (!Array.isArray(input.assumptions) || input.assumptions.some((value) => typeof value !== 'string')) {
            fail('Annahmen sind unvollständig');
        }
        ['informationTrack', 'searchStrategyId', 'searchProfileId', 'objectiveId'].forEach((key) => text(plan[key], key));
        ['informationBoundaryHash', 'ruleInventoryHash', 'knowledgePackSelectionHash',
            'knownStructureCatalogHash', 'budgetHash', 'contentHash'].forEach((key) => hash(plan[key], key));
        if (!Array.isArray(plan.backendIdentities) || !plan.backendIdentities.length
                || plan.backendIdentities.some((value) => typeof value !== 'string')) fail('Backend-Identitäten fehlen');
        integer(plan.deterministicSeed);
        if (!STATES.includes(outcome.state)) fail('Nicht unterstützter Run-Zustand');
        text(outcome.terminalReason, 'terminalReason');
        const remaining = remainingWork(outcome.configuredWork, outcome.consumedWork);
        if (outcome.state === 'CREATED' && (integer(outcome.configuredWork) !== 0n
                || integer(outcome.consumedWork) !== 0n || outcome.terminalReason !== 'NOT_STARTED')) {
            fail('Ungültiger CREATED-Zustand');
        }
        if (outcome.state === 'BUDGET_EXHAUSTED' && (integer(outcome.configuredWork) === 0n || remaining !== '0')) {
            fail('Erschöpftes Budget muss vollständig verbraucht sein');
        }
        ['canonicalWorkLedgerHash', 'runtimeDiagnosticsHash', 'contentHash'].forEach((key) => hash(outcome[key], key));
        const artifacts = workspace.artifacts;
        if (!Array.isArray(artifacts) || artifacts.length !== ROLES.length
                || new Set(artifacts.map((item) => item.role)).size !== ROLES.length) {
            fail('Artefaktrollen fehlen oder sind doppelt');
        }
        artifacts.forEach(validateArtifactReference);
        return freeze(workspace);
    }

    function createStore(load, onChange = () => {}) {
        let generation = 0;
        let current = freeze({status: 'EMPTY', digest: '', role: '', generation: '', workspace: null, raw: '', error: ''});
        function requireGeneration(value, candidate) {
            if (typeof value !== 'string' || (value !== '' && (!candidate || !/^(0|[1-9][0-9]*)$/.test(value)
                || !Number.isSafeInteger(Number(value))))) fail('Ungültige Replay-Generierung');
        }
        function publish(value) {
            current = freeze(value);
            onChange(current);
        }
        async function execute(digest, role, loader, candidate = '', edge = '', selectedGeneration = '') {
            const token = ++generation;
            publish({status: 'LOADING', digest: digest || '', role: role || '', candidate, edge,
                generation: selectedGeneration, workspace: null, raw: '', error: ''});
            try {
                if (digest !== null && (typeof digest !== 'string' || !DIGEST.test(digest))) fail('Ungültige Run-ID');
                if (role && !ROLES.includes(role)) fail('Ungebundene Artefaktauswahl');
                if (candidate && !HASH.test(candidate)) fail('Ungültige Kandidaten-ID');
                if (edge && (!candidate || !/^[1-9][0-9]*$/.test(edge))) fail('Ungültige Graphkanten-Auswahl');
                requireGeneration(selectedGeneration, candidate);
                const reply = await loader();
                if (token !== generation) return;
                const workspace = decode(reply, digest);
                publish({status: 'READY', digest: workspace.runId.slice(7), role: role || '', candidate, edge, generation: selectedGeneration,
                    workspace, raw: reply.raw, error: ''});
            } catch (error) {
                if (token !== generation) return;
                publish({status: 'ERROR', digest: digest || '', role: role || '', generation: '', workspace: null, raw: '',
                    error: error instanceof Error ? error.message : String(error)});
            }
        }
        return Object.freeze({
            state: () => current,
            open: (digest, role = '', candidate = '', edge = '', selectedGeneration = '') =>
                execute(digest, role, () => load(digest), candidate, edge, selectedGeneration),
            import: (loader) => execute(null, '', loader),
            clear: () => {
                generation++;
                publish({status: 'EMPTY', digest: '', role: '', generation: '', workspace: null, raw: '', error: ''});
            },
            selectRole: (role) => {
                if (!ROLES.includes(role)) fail('Ungebundene Artefaktauswahl');
                if (current.status !== 'READY') fail('Kein gespeicherter Run geöffnet');
                publish({...current, role});
            },
            selectCandidate: (candidate, edge = '', role = edge ? 'SEARCH_GRAPH' : 'CANDIDATE_DOSSIERS', selectedGeneration = '') => {
                if (current.status !== 'READY') fail('Kein gespeicherter Run geöffnet');
                if (!HASH.test(candidate) || (edge && !/^[1-9][0-9]*$/.test(edge))) fail('Ungültige Kandidatenauswahl');
                if (!ROLES.includes(role)) fail('Ungebundene Artefaktauswahl');
                requireGeneration(selectedGeneration, candidate);
                publish({...current, candidate, edge, role, generation: selectedGeneration});
            }
        });
    }

    window.RegelsucheRunWorkspace = Object.freeze({createStore, parseExactJson, remainingWork, roles: ROLES});
})();

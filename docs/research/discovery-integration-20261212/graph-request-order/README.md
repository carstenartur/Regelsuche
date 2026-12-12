# Out-of-order graph response regression

PR [#1688](https://github.com/carstenartur/Regelsuche/pull/1688) prevents an older asynchronous graph reload from replacing a newer graph, Mermaid export, or error state. Each completion is checked against the latest request identity. This is separate from the screenshot-readiness correction; no cause of the earlier five-pixel discrepancy is claimed.

## Actual Java and browser qualification

The exact new `GraphOverlayBrowserFlowTest.graphReloadDiscardsStaleResponses` from commit `c4830c47808680821e96900ca71fc99c326a9b42` was compiled under Java 25 with `-Xlint:all -Werror`. The same test ran through the real Java `RegelsucheAppEnvironment`, production HTTP server and pinned Chromium/Playwright stack in both arms. Only the served `web/app.js` differed. The test deliberately controls fetch promise completion; it does not replace the real DOM, event handler, Java server, or browser runtime.

| Source of served app.js | Four stale-completion cases | Current-error control | JUnit result |
| --- | --- | --- | --- |
| Original main `74f81772` | All four fail | Pass | One failing test, no skip |
| Corrected PR `c4830c47` | All four pass | Pass | One passing test, no skip |

The returned vectors are exactly `[false,false,false,false,true]` and `[true,true,true,true,true]`. Full outputs, XML, compiler output, runtime commands, source identities and executable classpath hashes are retained alongside this file. No retry or tolerance change was needed.

The existing compiled server/dependency reactor from `3c058aced7ed1fc373ae23972fbafea59de011d4` was reused, with the exact PR test and served resource overlaid first on its classpath. `qualification.json` verifies the identical `WebWorkbenchServer.java` blob in that source, the PR and research integration base. This targeted local test does not claim a fresh whole-reactor build or the complete pinned Docker environment. The final integrated source still requires the unchanged full hosted product and browser gates before merging to main.

The original PR had a preflight failure on stale strategy code references inherited from main; the research integration already carries the independently tested reference repair. That failure is preserved in the original run [48981413250](https://github.com/carstenartur/Regelsuche/actions/runs/48981413250). No review, check, or issue is closed merely by this local result, and issue #669 remains broader than this fix.

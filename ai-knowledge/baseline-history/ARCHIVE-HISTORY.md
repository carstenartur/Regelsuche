# Historical AI-Knowledge archives

The 65 compressed historical files listed below are retained byte-for-byte in
[commit `2897509b4299c7793bd53884fd9b4b6fd3c400e4`](https://github.com/carstenartur/Regelsuche/commit/2897509b4299c7793bd53884fd9b4b6fd3c400e4).
Current checkouts omit **39,560,119 bytes (37.73 MiB)** of archive bodies.
Full-history clones still retain the original Git objects; no history is rewritten.

The [machine-readable archive manifest](../../docs/maintenance/archived-evidence-20261213.json)
records the source commit, original repository path, byte count, SHA-256 and Git
blob identity for every entry in group `ai-history`. The table below reproduces
that group's paths, sizes and SHA-256 values. It includes accepted and rejected
runs, compressed logs, original CI indexes and native reproduction bundles.
Their original acceptance status and claim boundaries remain those of their
historical provenance; storing or restoring an archive does not execute a gate.

## Restore for a historical audit

Run this from the repository root with Python 3 and Git available:

```bash
evidence_output=$(mktemp -d)
python3 scripts/maintenance/restore-historical-evidence.py \
  --group ai-history --output "$evidence_output/restored"
```

The restored files use their original repository-relative paths below the output
directory. Consult the helper's output for verification results. Use the restored
paths for historical commands that read these archive bodies; the other retained
JSON reports, policies and projection sources remain in the current checkout.
The immutable Git links below also provide access to each original file.

## Inputs that remain in current checkouts

The current `ai-knowledge/complexity-baseline.json`, policies, uncompressed
historical reports and historical projection sources remain available. In
particular, `ComplexityHotspotsTest.matchesRetainedDecisionForEveryMethod`
still reads these two unchanged historical fixtures:

- [complexity-hotspot-report.json](2026-10-11-maind7ec8b51/complexity-hotspot-report.json),
  23,881 bytes.
- [main-native-complexity.json](2026-11-10-main-c267b7f/main-native-complexity.json),
  20,766 bytes.

The current Maven quality collection consumes fresh results under
`target/ai-knowledge/`. The [current retention map](../../regelsuche-release/src/main/resources/quality-collection/retention-map.json)
describes those required results. It does not require every historical compressed
run to be materialized before the ordinary build.

## Historical documents with bound original bytes

The following documents themselves have recorded SHA-256 identities. Their
original bytes and relative links are therefore preserved. Open their immutable
Git views to follow those relative archive links, or use the restored archive
paths for a local audit. Their provenance, manifests and runtime records have
not been rewritten to describe this storage change.

| Historical document at the retained commit | Binding that is preserved | Archive links in that document |
| --- | --- | --- |
| [2026-11-20-main-f10e4c08/independent-review.md](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-f10e4c08/independent-review.md) | `provenance.json`: `retainedFiles` and independent review receipt | `original-ci-index.json.gz`, `aiKnowledgeCheck.log.gz` |
| [2026-12-10-main-cfce407b/README.md](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-cfce407b/README.md) | The three original `source-verification.json.gz` indexes listed below | `accepted-index.json.gz` |
| [2026-12-10-main-f2546b98/README.md](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-f2546b98/README.md) | The same three original source-verification indexes | `accepted-index.json.gz` |
| [2026-12-12-main-31094538/README.md](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-31094538/README.md) | `manifest.json`: `files.README.md` | `accepted-index.json.gz` |

The source-verification indexes are retained unchanged in the original
`2026-12-11-main-7587702a`, `2026-12-11-main-da6ffdde` and
`2026-12-11-main-dea471a0` directories; each compressed index is included in the
archive inventory below. They bind the two December 10 README files as well as
the earlier independent review. Historical command transcripts and JSON paths
continue to name their original inputs; restore those inputs before replaying
such commands.

## Archive inventory

All paths below are relative to `ai-knowledge/baseline-history/`. Every link
selects the same immutable source commit. Sizes refer to the original compressed
bytes, not their expanded contents.

| Original archive | Bytes | SHA-256 |
| --- | ---: | --- |
| [2026-10-09-mainae6b36e/raw-reports.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-10-09-mainae6b36e/raw-reports.tar.gz) | 2,642,182 | `3a6a4f1f7d9b3b1db0eab754960a17eb44cf73268204f1a801ea87871b1cdf7b` |
| [2026-10-11-maind7ec8b51/raw-reports.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-10-11-maind7ec8b51/raw-reports.tar.gz) | 1,431,548 | `d6b9c747affd6a9c201c2e39b228c7466d37eef79db8dd3af17d76104888904b` |
| [2026-10-11-maind7ec8b51/supporting-evidence.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-10-11-maind7ec8b51/supporting-evidence.tar.gz) | 1,527,860 | `ec104517baaaa110c6311a9dd48dbcbae635a83319ac0cd59a27e0c824638b2e` |
| [2026-11-20-main-c268eedc/aiKnowledgeCheck.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-c268eedc/aiKnowledgeCheck.log.gz) | 959 | `e8d2e6ae2a1f1e94105f274147474a1dc9ae26e3938998351c8330993de283b0` |
| [2026-11-20-main-c268eedc/original-ci-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-c268eedc/original-ci-index.json.gz) | 62,718 | `b37793e54efe0311bbaedded1e9a0dcc23160507e53228589b2256000bee1483` |
| [2026-11-20-main-c268eedc/raw-reports.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-c268eedc/raw-reports.tar.gz) | 1,746,508 | `c730e63454850cc6f67fdbbbab52eb3116594fdab8c166b82f714a3e193b0fde` |
| [2026-11-20-main-e115dca8/aiKnowledgeCheck.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-e115dca8/aiKnowledgeCheck.log.gz) | 959 | `ac10b1d79ad2242589c2c03003fbef3f262e3158ca3585bdc00db5a30ea29a21` |
| [2026-11-20-main-e115dca8/original-ci-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-e115dca8/original-ci-index.json.gz) | 62,693 | `62bc9a6c88e476266342c8969fcdf2141662faa8090ac568fdf0955311a216e4` |
| [2026-11-20-main-e115dca8/raw-reports.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-e115dca8/raw-reports.tar.gz) | 1,736,520 | `5be5297c8fd58854b7d1a2105a2bfae304d76d4e66e4b451c5679a21138f13cf` |
| [2026-11-20-main-f10e4c08/aiKnowledgeCheck.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-f10e4c08/aiKnowledgeCheck.log.gz) | 962 | `4ed5cc716918f02568385cdaed4d69850a2e97661f629a7503281d31fe2d0dec` |
| [2026-11-20-main-f10e4c08/original-ci-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-f10e4c08/original-ci-index.json.gz) | 62,708 | `d73def62b47b0e57cd73629ecaf877a09653b6645cfbaf80dd40114114adf09f` |
| [2026-11-20-main-f10e4c08/raw-reports.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-20-main-f10e4c08/raw-reports.tar.gz) | 1,716,067 | `7ca85fd795ce1a9aaf15bf6364316a5fa8bcc74c1ccbb40345eafad6a0267849` |
| [2026-11-24-main-31549319/original-reports.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-11-24-main-31549319/original-reports.zip) | 13,851 | `705e555bb2ea157ab6827852a733835effc6f44943309571cab8fccb053c4192` |
| [2026-12-10-main-cfce407b/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-cfce407b/accepted-index.json.gz) | 61,828 | `05480bc42eb53a820f308697a8017d6fc511d8c3f614422f35705b3cb784b7e5` |
| [2026-12-10-main-e5b45211/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/accepted-index.json.gz) | 61,832 | `f9ea008bea7f94c25c6b4010fbbcbd09fd895302a015e041b7c16efa70e9ea15` |
| [2026-12-10-main-e5b45211/candidate-1630-integration/cohort-tests-online.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1630-integration/cohort-tests-online.log.gz) | 9,676 | `dd4091f09b34b18c2a7641b1f352a9f348ca046265e7183ec74456c03df08593` |
| [2026-12-10-main-e5b45211/candidate-1630-integration/cohort-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1630-integration/cohort-tests.log.gz) | 5,124 | `2547e143afe02c295c8849ec73b2c1e9e237ae36d041b66bc77aaf5d994bd613` |
| [2026-12-10-main-e5b45211/candidate-1635-integration/maven-cohort-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1635-integration/maven-cohort-tests.log.gz) | 3,198 | `10f3a731df1e75ddb2904135896341602a845c9db56fb64f4ba9891503040e79` |
| [2026-12-10-main-e5b45211/candidate-1638-integration/maven-cohort-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1638-integration/maven-cohort-tests.log.gz) | 3,222 | `2f039385fe2b9d18940bd0efd77610b43b214490414b2bbe10ebb350bb2a152f` |
| [2026-12-10-main-e5b45211/candidate-1639-integration/maven-cohort-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1639-integration/maven-cohort-tests.log.gz) | 3,590 | `0363a44d36732ea0f228f967d4041eadaefc11f691859a8fd1db2576de214125` |
| [2026-12-10-main-e5b45211/candidate-1640-integration/maven-integration.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1640-integration/maven-integration.log.gz) | 3,129 | `738b9b9db7927c02fd57d0308f770bb5dda047a330e191b0512a411670c7b104` |
| [2026-12-10-main-e5b45211/candidate-1640-integration/maven-product-package.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1640-integration/maven-product-package.log.gz) | 2,722 | `8608918e9f49b7c97c26fb52c6d33ee4554607c2b4020445ae88231cbac80842` |
| [2026-12-10-main-e5b45211/candidate-1640/maven-integration.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1640/maven-integration.log.gz) | 3,064 | `ca2b8015e0dc1c5b37a5f22b4e4f036d3b7a47a3d9fe828a81e2042a24490c8e` |
| [2026-12-10-main-e5b45211/candidate-1640/maven-product-package.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1640/maven-product-package.log.gz) | 2,956 | `3a07d01954f57698b7689c8233fa370604b020c29d28dc63df94cdedfe514f6d` |
| [2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-first-timeout.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-first-timeout.log.gz) | 13,567 | `9f32af0283fd98d7f2fb963bae480d64cad5dd8e50fd6ff7667042e0484a7054` |
| [2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-suite-retry.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-suite-retry.log.gz) | 13,208 | `a15bab50e8972ba1f4894c848d6b97c276bdd0c0a8a8c8ca859a457187cf5ae2` |
| [2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-top-level-api-complement.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-app-consumers/app-top-level-api-complement.log.gz) | 4,624 | `320f3247d9fa5b117c86a99d7e8d9d0aa3533f29f8da2e926a3d80a2799a52aa` |
| [2026-12-10-main-e5b45211/candidate-1642-app-consumers/original-app-reproduction.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-app-consumers/original-app-reproduction.log.gz) | 10,856 | `14a93fb1b38dbf34792fe3dd75984a6a7b16da98336381db0ca0a805b703e505` |
| [2026-12-10-main-e5b45211/candidate-1642-app-consumers/strict-original-warning.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-app-consumers/strict-original-warning.log.gz) | 4,955 | `79b6baafa4edcf230742c50411c9fa4602e14fc511fe21aa11213ec6e664aa43` |
| [2026-12-10-main-e5b45211/candidate-1642-main712-integration/maven-integration.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-main712-integration/maven-integration.log.gz) | 4,621 | `99d2d8a768af58ea364bfe4843be045e4d582f3cba0ad2cc5948c125442397e2` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/focused-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/focused-tests.log.gz) | 2,551 | `5f36511fff80f3b0d827eceda4f1140ffabcb20dcc7192f8cd4e1963434f4d21` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/intermediate-rewriting-rejection.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/intermediate-rewriting-rejection.log.gz) | 272 | `926201d823905097c05e714b45b1a6eda23b947a80e126778bc566187f10d09b` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/original-ci-gradle.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/original-ci-gradle.log.gz) | 87,070 | `420d3adb562f68efad50b79a22c17caf5d396e57ff1114bf90f0ea44f744b7fb` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/original-legacy-rejection.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/original-legacy-rejection.log.gz) | 208 | `42e6c14c372373d454878d765405e18f492faa73c99123ab345c6dc2d8092111` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/public-replay-a.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/public-replay-a.log.gz) | 58 | `aac3dba10cdecc42258f5241be15744bd416fb4bc757eb3f785d14ababcf5cc2` |
| [2026-12-10-main-e5b45211/candidate-1642-publication/public-replay-b.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-publication/public-replay-b.log.gz) | 58 | `aac3dba10cdecc42258f5241be15744bd416fb4bc757eb3f785d14ababcf5cc2` |
| [2026-12-10-main-e5b45211/candidate-1642-release/release-dependency-plugin-warmup.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-release/release-dependency-plugin-warmup.log.gz) | 6,769 | `5c9013de34c7b718d69955af366844bddac09d79e1da0df640b654045cbcffb0` |
| [2026-12-10-main-e5b45211/candidate-1642-release/search-identity-release-complete.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-release/search-identity-release-complete.log.gz) | 6,017 | `990cf8fc19944a396b0004e6084717cfa03f0982adbcef2e61d99a2a2f7048f6` |
| [2026-12-10-main-e5b45211/candidate-1642-release/search-identity-release-missing-local-plugin.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1642-release/search-identity-release-missing-local-plugin.log.gz) | 6,734 | `0ad243b00c0ca530ef094a6b010083f31db4e5dbc9a8409c1707b407827f8323` |
| [2026-12-10-main-e5b45211/candidate-1643-main712-integration/maven-integration.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1643-main712-integration/maven-integration.log.gz) | 3,032 | `57217ebee3cdc08869fff3618a7e2aba6f5f05bea0f0964e5df1f56f84c3e758` |
| [2026-12-10-main-e5b45211/candidate-1645-integration/maven-cohort-tests.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-1645-integration/maven-cohort-tests.log.gz) | 1,673 | `9b2c081f1294c9a533e170c84432b9d4cff7934836b293dddedba9ab3c44cbf1` |
| [2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/focused-product-regressions.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/focused-product-regressions.log.gz) | 552 | `ca7aa3d685862123156c632c8f534c415132255a28236458ff43e4a8a92f42fd` |
| [2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/negative-original-controller.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/negative-original-controller.log.gz) | 606 | `c98c2ee9b83e71a26c77fe4e2d4d4335ee2446566342e11a2ee8b765538930ab` |
| [2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/positive-patched-controller.log.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-e5b45211/candidate-669-keyboard-duplication/positive-patched-controller.log.gz) | 360 | `9e75bb810bb23d3ecb655c849919538e76aadf7de7b2735f3837dbf8d9846817` |
| [2026-12-10-main-f2546b98/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-10-main-f2546b98/accepted-index.json.gz) | 61,714 | `2ef7935ef827979829d431c2ca5ff842999e70b95cb323a5cf5efade40300d16` |
| [2026-12-11-main-7587702a/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-7587702a/native-reproduction.tar.gz) | 3,312,574 | `22fd8a7948845ee9713547f90b8d846706409c715e75f0eaee3ee8baab1dd106` |
| [2026-12-11-main-7587702a/source-verification.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-7587702a/source-verification.json.gz) | 775,942 | `348cf342fc7e724f733aa02bd833fc5d4b8281f7249e044b28f228195e513ec7` |
| [2026-12-11-main-a8e5c76d/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-a8e5c76d/native-reproduction.tar.gz) | 3,269,478 | `2378b11b9c169da38275a70985cd662a2a56a5ab4384bdafb7a883338761c0da` |
| [2026-12-11-main-d6187057/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-d6187057/native-reproduction.tar.gz) | 3,395,588 | `f538e2b69bd669dbee882f0df67be22272bec97c50ceca8cca8d91114035afba` |
| [2026-12-11-main-d6187057/rejected-e9f9d88e/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-d6187057/rejected-e9f9d88e/native-reproduction.tar.gz) | 3,300,905 | `13acfaaceff3773ca6ea24b7d162159dbb4de1eac315eac472650952d0e8d49b` |
| [2026-12-11-main-da6ffdde/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-da6ffdde/native-reproduction.tar.gz) | 3,167,096 | `c2c814ba1ebb04a3200b4620471b0005f0195d911bfd6a472b0782b6899387f2` |
| [2026-12-11-main-da6ffdde/source-verification.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-da6ffdde/source-verification.json.gz) | 768,027 | `db8d228d9f6ff71adfab99cfecf6df7ec8c3e58990f84bd40371fedbc08d745e` |
| [2026-12-11-main-dea471a0/native-reproduction.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-dea471a0/native-reproduction.tar.gz) | 3,280,107 | `26991e054d98bd1e6176fb7a4a58ebe596fcef6d9492569c0267600278a5498d` |
| [2026-12-11-main-dea471a0/rejected-combined-native.tar.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-dea471a0/rejected-combined-native.tar.gz) | 2,449,746 | `fb37e0c80d40e4314070abc99531d9c659b9cd3c001457ebe788addfca2b7c12` |
| [2026-12-11-main-dea471a0/source-verification.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-dea471a0/source-verification.json.gz) | 774,651 | `c3c4d91a181f891159346ad0614d18a52e8b797b8264449f8f8cd17aa72e12e0` |
| [2026-12-11-main-e7885a07/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/accepted-index.json.gz) | 61,808 | `99f19b39a6028db3165d34e8359349eac52f9b463fc532ca1a0adf87e626f754` |
| [2026-12-11-main-e7885a07/candidate-1638-integration/qualification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/candidate-1638-integration/qualification.zip) | 46,983 | `dfb796b6cfc8b85109cd4abea5e6464742078476486200b24108643b5e5f3c0d` |
| [2026-12-11-main-e7885a07/candidate-1639-integration/qualification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/candidate-1639-integration/qualification.zip) | 88,524 | `f00306b885943dfef112760db3a91bcf289bd8d1c49cb529fb798fa740722949` |
| [2026-12-11-main-e7885a07/candidate-1640-integration/qualification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/candidate-1640-integration/qualification.zip) | 34,882 | `c08464b4d14f48519481463e8dd6167e69683a3dd65ce696cb66bfb09b3d17c0` |
| [2026-12-11-main-e7885a07/candidate-1642-main-integration/qualification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/candidate-1642-main-integration/qualification.zip) | 46,069 | `2d35d5543c2d6b3bfefd489007d9afbeb6fe1ba81cba9021cdf8e419fec519e8` |
| [2026-12-11-main-e7885a07/candidate-1645-consumers/qualification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-11-main-e7885a07/candidate-1645-consumers/qualification.zip) | 324,344 | `fb5e7d753b47f3cca9677e89818fadf72aed3dc55f576ef08de350bccc137e9c` |
| [2026-12-12-main-31094538/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-31094538/accepted-index.json.gz) | 62,514 | `4ed88927db48f112ac016d7adde2cb8968ef6e3f8156a6fc2b3ba166a974b133` |
| [2026-12-12-main-64850fc5/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-64850fc5/accepted-index.json.gz) | 62,443 | `f9ba11f764f8db95bbfe250d5fb6d8e7e4b4c07c86b6fafa79c379f5fc3e6ea7` |
| [2026-12-12-main-e7e4c929/accepted-index.json.gz](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-e7e4c929/accepted-index.json.gz) | 62,479 | `30baffa749c4a09ede8ee93e0a95aac5c25b03883a5e96de74b671f958e5c07d` |
| [2026-12-12-main-e7e4c929/rejected-39d6007/repository-verification.zip](https://github.com/carstenartur/Regelsuche/blob/2897509b4299c7793bd53884fd9b4b6fd3c400e4/ai-knowledge/baseline-history/2026-12-12-main-e7e4c929/rejected-39d6007/repository-verification.zip) | 2,880,578 | `364fa0720cb07458dc331e72d7ec5741bf795f53fb661d25fc5d3f5cfacfcd72` |

#!/usr/bin/env bash
# Offline contract test. Require the read-only gh stub before sourcing the client.
set -euo pipefail
cd "$(dirname "$0")"
sha=0123456789abcdef0123456789abcdef01234567

gh() {
    [[ $1 == api && $2 == --method && $3 == GET ]] || return 90
    case "${*:4}" in
        repos/carstenartur/Regelsuche/actions/runs/99)
            jq -n --arg sha "$sha" '{event:"pull_request", conclusion:"failure", workflow_id:7,
                head_repository:{full_name:"carstenartur/Regelsuche"}, head_branch:"dependabot/test",
                head_sha:"h", pull_requests:[{number:8, head:{sha:"h"}, base:{sha:$sha, ref:"main"}}]}' ;;
        repos/carstenartur/Regelsuche/pulls/8)
            jq -n --arg sha "$sha" --arg test "$scenario" '{head:{sha:"h"}, base:{sha:$sha},
                user:{login:(if $test=="author" then "someone" else "dependabot[bot]" end)}}' ;;
        "repos/carstenartur/Regelsuche/actions/workflows/7/runs?event=push&head_sha=$sha&per_page=100 --paginate")
            echo '{"workflow_runs":[]}'
            if [[ $scenario != empty ]]; then
                jq -n --arg sha "$sha" '{workflow_runs:[{id:44, workflow_id:7, event:"push",
                    head_branch:"main", head_sha:$sha, conclusion:"failure"}]}'
            fi ;;
        "repos/carstenartur/Regelsuche/actions/runs/99/jobs?filter=latest&per_page=100 --paginate" | \
        "repos/carstenartur/Regelsuche/actions/runs/44/jobs?filter=latest&per_page=100 --paginate")
            local side=base
            [[ $4 != */99/* ]] || side=pr
            jq -n --arg side "$side" --arg test "$scenario" '
                {total_count:(if $test=="truncated" then 2 else 1 end),
                 jobs:[{name:"CI", conclusion:"failure", steps:(if $test=="steps" then [] else
                     ["shared",$side] | map({name:.,conclusion:"failure"}) end)}]}' ;;
        *) echo "Unexpected request $*" >&2; return 91 ;;
    esac
}

export -f gh
export sha
run() { scenario=$1 bash -c 'declare -F gh >/dev/null || exit 92; source ./compare-dependabot-run.sh 99'; }
reject() {
    local output rc=0
    output=$(run "$1" 2>&1) || rc=$?
    [[ $rc == 1 && $output == *"Comparison unavailable. $2"* ]] || {
        printf 'Unexpected result for %s (%s)\n%s\n' "$1" "$rc" "$output" >&2
        exit 1
    }
}

run compare | sed -n '/^{/,/^}/p' | jq -e '
    . == {both:[{job:"CI",step:"shared"}], prOnly:[{job:"CI",step:"pr"}],
          baseOnly:[{job:"CI",step:"base"}]}' >/dev/null
reject empty 'No conclusive push run'
reject truncated 'Incomplete job or step metadata for run 99.'
reject steps 'Incomplete job or step metadata for run 99.'
reject author 'The PR author is not Dependabot.'
echo '5 offline comparisons passed.'

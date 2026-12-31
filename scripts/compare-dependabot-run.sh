#!/usr/bin/env bash
# Read existing Actions metadata only. The caller supplies the failed run ID.
set -euo pipefail

if [[ $# != 1 || ! $1 =~ ^[1-9][0-9]*$ ]]; then
    echo 'Usage: bash scripts/compare-dependabot-run.sh RUN_ID' >&2
    exit 2
fi
repo=carstenartur/Regelsuche
api() { gh api --method GET "repos/$repo/$1" "${@:2}"; }
unavailable() { printf 'Comparison unavailable. %s\n' "$1" >&2; exit 1; }

run=$(api "actions/runs/$1")
ref=$(jq -ce --arg repo "$repo" '
    select(.event == "pull_request" and .conclusion == "failure"
           and .head_repository.full_name == $repo
           and (.head_branch | startswith("dependabot/")))
    | .head_sha as $head
    | [.pull_requests[] | select(.head.sha == $head)]
    | select(length == 1) | .[0]
    | select((.base.sha | test("^[0-9a-f]{40}$")) and (.number | type == "number"))
' <<< "$run") || unavailable 'Expected a failed Dependabot run with one matching PR.'
number=$(jq -r '.number' <<< "$ref")
base=$(jq -r '.base.sha' <<< "$ref")
pr=$(api "pulls/$number")
jq -e '.user.login == "dependabot[bot]"' <<< "$pr" >/dev/null ||
    unavailable 'The PR author is not Dependabot.'
printf 'PR #%s, failed run %s, recorded base %s\n' "$number" "$1" "$base"
if ! jq -e --argjson ref "$ref" '.head.sha == $ref.head.sha and .base.sha == $ref.base.sha' <<< "$pr" >/dev/null; then
    echo 'The PR or its base has moved. Results apply only to the recorded revisions.'
fi

workflow=$(jq -er '.workflow_id | numbers' <<< "$run")
branch=$(jq -er '.base.ref' <<< "$ref")
match=$(api "actions/workflows/$workflow/runs?event=push&head_sha=$base&per_page=100" --paginate |
    jq -sce --arg sha "$base" --arg branch "$branch" --argjson workflow "$workflow" '
        [.[].workflow_runs[] | select(.workflow_id == $workflow and .event == "push"
          and .head_sha == $sha and .head_branch == $branch)]
        | max_by(.id) | select(.conclusion == "success" or .conclusion == "failure")
    ') || unavailable 'No conclusive push run of this workflow on the recorded base.'
previous=$(jq -er '.id | numbers' <<< "$match")
result=$(jq -r '.conclusion' <<< "$match")
printf 'Base run %s finished with %s.\n' "$previous" "$result"

failed_steps() {
    api "actions/runs/$1/jobs?filter=latest&per_page=100" --paginate |
        jq -sce --arg conclusion "$2" '
            [.[].jobs[]] as $jobs
            | select(($jobs | length) == .[0].total_count and .[0].total_count > 0)
            | [$jobs[] | select(.conclusion == "failure")] as $failed
            | select((($failed | length) > 0) == ($conclusion == "failure"))
            | select(all($failed[]; any(.steps[]?; .conclusion == "failure")))
            | [$failed[] | .name as $job | .steps[] | select(.conclusion == "failure")
                | {job: $job, step: .name}] | unique
        ' || unavailable "Incomplete job or step metadata for run $1."
}
current=$(failed_steps "$1" failure)
prior=$(failed_steps "$previous" "$result")
jq -n --argjson current "$current" --argjson prior "$prior" '
    {both: ($current - ($current - $prior)), prOnly: ($current - $prior), baseOnly: ($prior - $current)}
'
echo 'Matching names do not establish the cause. Check the logs before drawing conclusions.'

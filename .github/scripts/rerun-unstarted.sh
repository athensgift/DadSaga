#!/usr/bin/env bash
# Re-runs a CI run whose jobs no runner picked up (ADR-0110).
#
# Usage: rerun-unstarted.sh <run id> <attempt>
#   REPO      owner/name (GitHub Actions sets GITHUB_REPOSITORY; REPO overrides it)
#   DRY_RUN=1 decides and prints, re-runs nothing
#   AS_OF     for a dry run on a past attempt: count only runs created up to this time (the attempt's `updated_at`),
#             as the workflow saw them when that attempt ended
#   GH_TOKEN  a token with actions: write and checks: read (actions: read is enough when DRY_RUN=1)
#
# It reads everything from the API by the run's id and attempt, so a dry run on a past attempt decides exactly as the
# workflow did when that attempt ended.
set -euo pipefail

run_id="${1:?usage: rerun-unstarted.sh <run id> <attempt>}"
attempt="${2:?usage: rerun-unstarted.sh <run id> <attempt>}"
repo="${REPO:-${GITHUB_REPOSITORY:?set REPO or GITHUB_REPOSITORY}}"
max_attempts=3
# What GitHub writes on a job it gave up finding a runner for, after about 15 minutes in the queue.
not_acquired='The job was not acquired by Runner'

skip() { echo "No re-run: $*"; exit 0; }

run="$(gh api "repos/$repo/actions/runs/$run_id/attempts/$attempt")"
conclusion="$(jq -r '.conclusion' <<<"$run")"
echo "Run $run_id, attempt $attempt: $conclusion ($(jq -r '.event + " on " + .head_branch' <<<"$run"))"

# A job no runner took ends `cancelled`, but the run then ends `failure` (or `startup_failure`), not `cancelled`.
case "$conclusion" in
  failure | cancelled | startup_failure) ;;
  *) skip "the attempt ended $conclusion" ;;
esac

# An outage that lasts fails every attempt; after the third a person re-runs it.
if (( attempt >= max_attempts )); then
  skip "attempt $attempt of at most $max_attempts"
fi
# Someone already re-ran it.
if [[ -z "${AS_OF:-}" ]]; then
  latest="$(gh api "repos/$repo/actions/runs/$run_id" --jq '.run_attempt')"
  if (( latest != attempt )); then
    skip "a later attempt exists"
  fi
fi

# The jobs that ended cancelled with no step started, and of those, the ones GitHub says no runner took. A job that a
# newer push or a person cancelled while it waited has no step started either, but carries no such annotation.
unstarted="$(gh api --paginate "repos/$repo/actions/runs/$run_id/attempts/$attempt/jobs?per_page=100" \
  --jq '.jobs[] | select(.conclusion == "cancelled")
        | select([.steps[]? | select(.started_at != null)] | length == 0) | "\(.id)\t\(.name)"')"
not_taken=()
while IFS=$'\t' read -r job_id job_name; do
  [[ -n "$job_id" ]] || continue
  if grep -qF "$not_acquired" <<<"$(gh api "repos/$repo/check-runs/$job_id/annotations" --jq '.[].message')"; then
    not_taken+=("$job_name")
  fi
done <<<"$unstarted"
if (( ${#not_taken[@]} == 0 )); then
  skip "no job was left without a runner"
fi
echo "Jobs no runner took: ${not_taken[*]}"

# A run created after this attempt started, for the same branch and event, is the one that counts. On a pull request
# `cancel-in-progress` (ci.yml) leaves only the newest; on a push branch a re-run would queue behind it in the same
# concurrency group and be replaced while pending. Either way re-running this one would only check an older commit.
workflow_id="$(jq -r '.workflow_id' <<<"$run")"
branch="$(jq -r '.head_branch' <<<"$run")"
event="$(jq -r '.event' <<<"$run")"
created="$(jq -r '.created_at' <<<"$run")"
head_repo="$(jq -r '.head_repository.full_name' <<<"$run")"
as_of="${AS_OF:-9999}"
newer="$(gh api -X GET "repos/$repo/actions/workflows/$workflow_id/runs" \
  -f branch="$branch" -f event="$event" -f created=">=$created" -F per_page=100 \
  --jq "[.workflow_runs[] | select(.id != $run_id and .created_at > \"$created\" and .created_at <= \"$as_of\"
         and .head_repository.full_name == \"$head_repo\")] | sort_by(.created_at) | last | .id // empty")"
if [[ -n "$newer" ]]; then
  skip "run $newer is newer for the same branch"
fi

if [[ "${DRY_RUN:-}" == 1 ]]; then
  echo "Would re-run run $run_id (dry run)"
  exit 0
fi
# `--failed` re-runs every job that failed or was cancelled, and the jobs that depend on them.
echo "Re-running the failed and cancelled jobs of run $run_id"
# A person may have re-run it since the check above; GitHub then refuses, and that is no failure.
gh run rerun "$run_id" --failed --repo "$repo" || skip "GitHub refused the re-run (already re-run?)"

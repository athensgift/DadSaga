# ADR-0110: A CI run whose jobs no runner took is re-run automatically, up to its third attempt, unless a newer run of the same branch replaced it

**Status:** Accepted (2026-12-09, by the owner). Until now the owner chose to leave CI as it was and re-run such
runs by hand; on 2026-12-09 the owner chose an automatic re-run over a self-hosted runner. It adds to ADR-0076
(what happens when a required check is left without a runner) and to ADR-0034's note on the `xcode-27` preview
image; it changes no workflow those ADRs describe.

## Context
- `package-tests`, `app-build` and `release-build` run on `runs-on: xcode-27`, the preview image pinned to
  `/Applications/Xcode_27.2.app` (ADR-0034, ADR-0074). The preview has few machines. A job sometimes waits 15
  minutes in the queue; GitHub then ends it `cancelled` with no step run and the annotation "The job was not acquired
  by Runner of type hosted even after multiple attempts". `android-tests`, on `ubuntu-latest`, passes meanwhile.
- The run then ends `failure` (once, `startup_failure`), not `cancelled`. `package-tests` and `app-build` are
  required checks (ADR-0076), so the pull request stays blocked until someone re-runs the failed jobs.
- In the last 100 CI runs (2026-11-29 to 2026-12-09), seven attempts ended this way: 46909726371, 47874616771,
  47942495450 (1st), 47889919706 and 48347643372 (1st and 2nd). Three runs were re-run by hand, two of them twice;
  the other two were left for a later push.
- Runs cancelled for other reasons look alike from the job alone (`cancelled`, no step started, a `started_at` set):
  `concurrency: cancel-in-progress` in `ci.yml` cancels a pull request's run when a newer push arrives, queued jobs
  included. 47871699374 is one: its macOS jobs waited 14 minutes and were cancelled at 17:06:13, two seconds after a
  new push started 47874616771. Re-running it would only check an older commit.

## Decision
- **A workflow of its own, `.github/workflows/rerun-unstarted.yml`,** on `workflow_run` for `CI`, `completed`. Its
  logic is in `.github/scripts/rerun-unstarted.sh`, which reads everything from the API by run id and attempt.
- **It re-runs an attempt only when all of these hold:**
  - the attempt ended `failure`, `cancelled` or `startup_failure`;
  - it is the first or second attempt (the third is left to a person, so an outage doesn't loop), and still the
    run's latest one (no one re-ran it already);
  - at least one job ended `cancelled` with no step started **and** carries GitHub's "not acquired by Runner"
    annotation. The annotation is what tells a job no runner took from one a newer push cancelled while it waited;
  - no newer CI run exists for the same branch, event and head repository (the newer run is the one that counts).
- **It re-runs with `gh run rerun <id> --failed`:** every failed or cancelled job, and the jobs that depend on them.
  A job that truly failed in the same attempt runs again too; for the jobs no runner took, that's what a person did.
- **The least the token needs:** `actions: write` (re-run), `checks: read` (the annotation), `contents: read` (the
  checkout) and nothing else. The job checks out only the script, from the default branch, with no credentials
  kept; no pull request's code is read or run. The branch name, which a fork chooses, goes into no shell command:
  the script reads it from the API as data.
- **It is not a required check and has no effect on the ruleset** (ADR-0076): its job name, `rerun-unstarted`, is
  none of the required names.

## Rejected
- **A self-hosted runner on the owner's Mac:** the repository is public, and a self-hosted runner would run the code
  of any fork's pull request on that machine.
- **Leaving it to a person** (the state before): a pull request opened in the evening waits until morning for a click.
- **Acting only on a `cancelled` run**, as first planned: a run whose jobs no runner took ends `failure`, so it would
  never have fired on any of the seven attempts above.
- **Telling the cases apart by timing or by `started_at`:** a job's `started_at` is set even when no runner came, and
  a newer push can arrive at any minute of the 15; only the annotation says why a job ended.
- **Re-running each job by id:** a run takes one re-run at a time, so a second job's re-run would be refused while the
  first runs.
- **A job inside `ci.yml` that waits and retries:** it would hold a runner for the whole wait, and a job can't re-run
  its own run before that run ends.

## Consequences
- **It takes effect only once merged into `develop`:** GitHub runs a `workflow_run` workflow from the default
  branch's copy of the file, so the pull request that adds it can't show it working.
- An attempt left without a runner is followed by at most two more without anyone acting, each after the 15-minute
  queue: a pull request whose macOS jobs no runner takes for 45 minutes still needs a person.
- A re-run started by this workflow is started by `github-actions[bot]`. If GitHub does not fire `workflow_run` for a
  run that bot re-ran, a run gets one automatic re-run instead of two; the attempt limit holds either way. Which of
  the two happens is seen on the first real outage after the merge.
- A person who cancels a queued run by hand has no "not acquired" annotation on its jobs, so it is not re-run.
- `release-build` runs on the same image after a merge into `develop` (ADR-0062) and is re-run the same way, unless
  a later push to that branch has started a run: that run checks the newer commit, and a re-run would wait behind it
  in the same concurrency group and be replaced while pending.
- To check a decision against a past attempt without re-running it:
  `AS_OF=<the attempt's updated_at> REPO=athensgift/DadSaga DRY_RUN=1 .github/scripts/rerun-unstarted.sh <run> <attempt>`.

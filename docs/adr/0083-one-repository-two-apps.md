# ADR-0083: One repository for the iOS app, the Android app and the website: releases per platform, `main` deleted, three required checks, the contract kept in step

**Status:** Accepted (2026-11-29, by the owner, in its PR, #129). Proposed on 2026-11-28.

The architect drafted it when the owner asked how to lay out the repository now that an Android client is coming
(ADR-0084), without the two apps' releases and Gitflow colliding. The analysis is `repo-layout.md`, in the owner's
planning notes, outside this repository. On 2026-11-28 the owner answered its seven questions, each as proposed:
- one repository;
- `main` deleted;
- an Android-only pull request may end the Swift jobs after their scope step;
- a rule change may defer its Kotlin port through `android/contract-pending.json`, which blocks only Android releases;
- "the same version" means a shared `major.minor`, with the patch per platform;
- iOS tags are `ios/v<version>`;
- the website stays in `web/`.

It changes:
- **ADR-0009:**
  - `main` is deleted.
  - Each app releases from `release/<platform>/<version>`, cut from `develop`.
  - The commit that shipped is tagged `<platform>/v<version>`, and the branch merges back into `develop`.
  - Hotfixes start from the platform's last tag.
- **ADR-0031:** the site stays in this repository and serves both apps. The Pages project, its production branch
  `develop` and its watch path `web/**` don't change.
- **ADR-0034** (§5, as ADR-0076 left it): `android-tests` runs on `ubuntu-latest`, outside the pinned image.
- **ADR-0048** (§5, through ADR-0060): an id ships with the first store release of either app.
- **ADR-0051:**
  - §1: the same pull request also changes Android's declarations.
  - §3: `major.minor` is shared by both apps and the patch is each app's own. Tags are `ios/v<version>` and
    `android/v<version>`, made on the release branch.
- **ADR-0060:**
  - Content ids, XP, titles and curves freeze with the first store release of either app.
  - `SchemaV1` and format 1 of the iOS copy freeze with the first App Store release.
  - Android's store and copy format freeze with its first Play production release.
- **ADR-0062:** release builds run per platform: after a merge into `develop`, and on pushes to that platform's release
  and hotfix branches. "A pull request into `main`" goes.
- **ADR-0074:** on a pull request whose every file is under `android/` or `docs/play/`, `package-tests` and `app-build`
  end after their scope step. Its rejection of "skipping CI for paths that can't break it" no longer covers paths no
  Swift tool reads.
- **ADR-0076:**
  - There are three required checks.
  - The ruleset protects `develop` only.
  - A tag ruleset protects `ios/v*` and `android/v*`.

## Context
- **What Android shares** (ADR-0084): a native Kotlin client, checked against the Swift core through a contract.
  - The contract is the content JSON, the three string catalogs, rule goldens written by Swift tests, design tokens,
    the hero's geometry and a few reference renders.
  - Apart from the content, it flows one way, from Swift to Kotlin.
  - The copy of the saga isn't shared: iOS keeps its Apple Archive `.dadsaga`, and Android has a format of its own.
- **The two apps release on their own.** The iOS release waits on the Apple Developer account, and Android starts now.
  Either may reach its store first.
- **ADR-0009's `main`** holds "released code only", so it can't mean "what shipped" for two apps. It has never held a
  release: it is still at the Phase 1 commit, an ancestor of `develop`.
- **ADR-0076 forbids path filters on required jobs.** GitHub leaves a required workflow that a path filter skipped
  "Pending", and it reports a job skipped by a condition as "Success".
- **No Swift tool reads `android/`.**
  - XcodeGen's sources are `App`, `Widget`, `UITests`, `SnapshotTests` and the package.
  - SwiftLint's `included` list has no `android/`.
  - The Swift tests read `contract/`, so that folder is not Android-only.
- **Cross-platform failures are a real cost.** A Swift flake, such as a stalled `AVAssetWriter` (ADR-0036), or the
  preview `xcode-27` image losing its Xcode patch (ADR-0034) would turn an Android pull request red. Auto-fix would
  then spend a session on code the pull request never touched.
- **The privacy rule and the site's images already tie `web/` to the apps.**
  - ADR-0051 §1 changes the privacy manifests and both privacy pages in one pull request.
  - The site's images come from `Tools/LaunchLogo` (from `HeroArt`) and from the demo sagas (ADR-0070).
- **Cloudflare Pages** builds this repository with the watch path `web/**`, and a skipped build shows no check.
  - A project on the Git integration can't switch to Direct Upload.
  - A community answer says its repository can't be changed.
  - Cloudflare points new projects to Workers.
- **Claude Code's context:**
  - A `.claude/rules` file with `paths:` loads only when Claude reads a matching file.
  - Auto memory belongs to one git repository.
  - Anthropic's monorepo guide gives a change that spans packages to one session.
- The repository is public, so standard hosted runners cost nothing. At most five macOS jobs run at once.

## Decision

### 1. One repository
- iOS stays at the root as it is: the reference implementation.
- **Added:**
  - `android/`: the Gradle root and `contract-pending.json`;
  - `contract/`: written by Swift tests and tools, replayed by Kotlin, with a README;
  - `docs/play/`: Android's store paperwork.
- `web/` stays and serves both apps.
- There is one decision log in `docs/adr`, numbered across both apps.
- The content stays in `Packages/DadSagaKit/Sources/Data/Resources`, where SwiftPM can bundle it. Gradle reads it in
  place.

### 2. Branches, releases and tags
- **`develop` is the one trunk:** GitHub's default branch and Cloudflare's production branch. `feature/<name>` branches
  start from it; Android work is named `feature/android-<name>`.
- **A release branch** is `release/ios/<version>` or `release/android/<version>`, cut from `develop`.
  - The version and the build number change there only (ADR-0051 §3).
  - Stabilising fixes are made on it.
- **The commit that shipped is tagged** `ios/v<version>` at App Store approval, or `android/v<version>` at the Play
  production rollout.
  - A GitHub Release is made for each tag.
  - The release branch merges back into `develop` through a pull request, with a merge commit, and is then deleted. It
    is never squashed or rebased, so the tagged commit stays in `develop`'s history and a hotfix from the tag merges
    cleanly.
- **A hotfix** is `hotfix/ios/<version>` or `hotfix/android/<version>`, from that platform's last tag. It is tagged the
  same way and merged into `develop`, with a merge commit too.
- **`main` is deleted** once the ruleset stops naming it. It holds no commit `develop` lacks.
- **A tag ruleset** forbids moving or deleting `ios/v*` and `android/v*`.

### 3. Versions
- **`major.minor` is shared:** it names the same features and rules on both apps. Each app releases it as `x.y.0` when it
  has them.
- **The patch is each app's own:** fixes and cards of one app.
- **Build numbers stay separate:** iOS's `CURRENT_PROJECT_VERSION` and Android's versionCode each only go up.

### 4. What a first release freezes
- **Content ids, XP, titles and skill curves:** the first store release of either app. That release branch writes
  `ShippedContentIDs.json`, and its guard holds for both apps from then on.
- **`SchemaV1`, `StoreV1` and format 1 of the iOS copy:** the first App Store release.
- **Android's Room schema and its own copy format:** its first Play production release.

### 5. CI
- **The required checks** are `package-tests`, `app-build` and `android-tests`, by job name, on `develop`.
  - None has an `if:`, and the workflow has no path filter (ADR-0076).
  - The ruleset gains `android-tests` the moment the pull request that adds the job merges.
- **The scope step** is the first step of each macOS job, on a pull request only.
  - It lists the files with `git diff --name-only --no-renames origin/<base>...HEAD`, from a full-depth checkout, so a
    file moved into `android/` is also listed under its old path.
  - If every file is under `android/` or `docs/play/`, it logs that no Swift tool reads them, and the job's later steps
    don't run.
  - A push to `develop`, a release branch or a hotfix branch runs everything.
  - The rule is an allow-list: any other path runs both jobs in full.
- **`android-tests`** runs on `ubuntu-latest`, in full, on every pull request and push. That covers the content, the
  three string catalogs and the goldens, so a change to them is checked by both platforms in its own pull request.
- **Release builds** aren't required:
  - `release-build` runs on pushes to `develop`, `release/ios/**` and `hotfix/ios/**`;
  - `android-release-build` runs on pushes to `develop`, `release/android/**` and `hotfix/android/**`.

### 6. The contract in step
- **A pull request that changes a rule records the goldens again.** It ports the Kotlin in the same pull request when
  it can.
- **When it doesn't port**, it adds each golden file whose replay now fails to `android/contract-pending.json`, naming
  the pull request.
- **How the Kotlin replay reads the list:**
  - a listed golden that fails is pending;
  - a listed golden that passes fails the job until it leaves the list;
  - an unlisted golden that fails fails the job.
- **The gate:** on a push to `release/android/**` and on its pull request into `develop`, `android-tests` fails while
  the list isn't empty. Android never ships a rule iOS has changed, ADR-0006's included.
- **When Android shows the Swift reference is wrong,** the Swift fix, the goldens and the Kotlin land in one pull
  request.

### 7. Privacy
- **A change in what either app handles** changes, in the same pull request, that app's declarations and both privacy
  pages (`web/privacy`, `web/el/privacy`). Such a change is:
  - a stored field;
  - a framework, SDK or library;
  - an Info.plist key, or an Android permission or component;
  - a required-reason API.
- **Each app's declarations:**
  - iOS: both privacy manifests, and the App Store label noted in `docs/RELEASE.md`;
  - Android: the merged-manifest allow-list and `docs/play/data-safety.md`.
- **The rule holds from Android's first pull request.**
- **The pages have a section per app.** Each section says from which version a change applies, because the apps reach
  their stores at different times while the site deploys from `develop`.

### 8. Agents and context
- **Each platform's commands live in a rule for its paths.** The root `CLAUDE.md` keeps what every session needs: the
  product rules, the habits, the subagents and Git.
  - `.claude/rules/ios.md` holds iOS's "Done = green" commands and the snapshot and audit notes, moved out of the root
    `CLAUDE.md`. Its paths are `App/**`, `Widget/**`, `UITests/**`, `SnapshotTests/**`, `Packages/**`, `Tools/**`,
    `project.yml` and `.swiftlint.yml`.
  - `.claude/rules/android*.md` hold Android's commands and rules, for `android/**`.
  - The edits to `CLAUDE.md` are the owner's.
- **Android gets its own agents:** `reviewer-android` reviews every Android pull request, and `ui-check-android` draws
  Android screens on the emulator.
  - `content`, `fact-check`, `architect`, `chores`, `quality` and `fable-hard` serve both apps.
  - A pull request touching both apps gets both reviewers.
- **Parallel iOS and Android sessions** each work in their own worktree, as `CLAUDE.md` already says.
- **Searches:** `android/.gradle/` goes into `.gitignore`. The existing `build/` entry already keeps Gradle outputs out
  of searches.

### 9. The website
`web/` stays, on the same Pages project, deployed from `develop` with the watch path `web/**`. Android pull requests make
no preview. The site's images keep coming from the iOS tools.

## Rejected
- **Two repositories, Android with a pinned copy of the content and contract.** That brings:
  - a second ruleset, CI, `CLAUDE.md`, set of agents and auto memory;
  - a bot holding a GitHub App token, since a pull request that a workflow opens with `GITHUB_TOKEN` waits for approval;
  - two pull requests for every card change and every Android privacy change;
  - drift found only after the iOS pull request has merged.

  It stays the way out (Consequences).
- **Three repositories, the site on its own:**
  - the privacy rule would hold for neither app;
  - it needs a new Cloudflare project and a move of `dadsaga.app` and `www`;
  - the image tools would write across repositories.
- **A repository for the content and the contract:**
  - three pull requests per card;
  - a third validator;
  - the goldens still written by Swift tests in the iOS repository.
- **The iOS repository as a submodule of Android's:**
  - the whole repository checked out, videos, music and snapshot images included;
  - its `CLAUDE.md` and rules loading into Android sessions;
  - detached HEADs for the agents.
- **The content as packages:** SwiftPM bundles only files inside a target's folder, and GitHub Packages needs a token
  even to install a public Maven package.
- **Moving iOS into `ios/`:** paths change in every tool, rule and agent, and in accepted ADRs that can't be edited.
- **Keeping `main` for iOS:** one app would have a branch for "shipped" and the other only tags.
- **Every check in full on every pull request:** Android work would wait on the Swift side and turn red with it.
- **A scope job with `if:` on the required jobs:** an Android-only pull request would need no macOS runner, but it puts
  back the `if:` that ADR-0076 forbade. It is held in reserve, in case the macOS image keeps holding Android pull
  requests up.
- **The Kotlin port always in the same pull request:** iOS rule work would wait on Android. The pending list allows the
  lag, but never into an Android release.

## Consequences
- **Releases:**
  - The two apps release on their own, from one trunk.
  - A tag says what each shipped, and hotfixes start from tags.
  - iOS's first tag is `ios/v1.0.0`.
- **Pull requests:**
  - A card change is one pull request, checked by both validators.
  - A rule change is one pull request, with the Kotlin port in it or with its goldens listed as pending.
- **CI:**
  - An Android-only pull request still waits for the two macOS jobs to start and stop, a minute or so. If the macOS
    image is down, the job can't start and holds the pull request.
  - Every pull request, iOS ones included, waits for `android-tests`.
- **Privacy:** the rule holds as written for both apps.
- **Upkeep:** one more merge back per release. Two reviewer agents to keep in step.
- **When to split Android out:** if someone else takes it over; if Android pull requests keep waiting on the macOS
  image; if the pending list stays non-empty for weeks; or if the repository passes about 1 GB. Then
  `git filter-repo --path android/ --path contract/` moves them with their history, and Android takes a pinned copy of
  the contract.

## Verification status
Not done.
- The behaviour of GitHub, Cloudflare and Claude Code above was read in their documentation on 2026-11-28.
- To check on the first pull requests:
  - an Android-only pull request whose macOS jobs end at the scope step;
  - a push to `develop` that runs everything;
  - the tag ruleset refusing a moved tag;
  - Pages making no preview for an Android-only pull request;
  - `.claude/rules/ios.md` loading when an iOS file is read.

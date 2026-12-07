# Branching model

The remote repository is the authoritative copy of all work. Local-only work is
undocumented and will not be assessed.

## Branches

- `main` — protected. Direct pushes are rejected by a branch protection rule; every
  change reaches `main` through a pull request. Force pushes and branch deletion are
  disabled.
- `feature/<stage-name>` — one branch per development stage, created from `main` when
  the stage begins and deleted after its pull request is merged. Deleting a merged branch
  is the convention this repository follows; the branch, its commits and the discussion
  stay readable from the pull request, so nothing is lost by not keeping a stale ref.

## Branches used

Six feature branches, each one pull request, each merged into `main` with a merge commit:

| Branch | PR | Stage | Merge commit |
|---|---|---|---|
| `feature/build-baseline` | #1 | Wrapper, pinned versions, toolchain, analysis and coverage wiring | `47ab90e` |
| `feature/domain-model` | #2 | `Book`, lifecycle, `ReadingList`, tag and rating indexes | `9bc37b1` |
| `feature/cli-persistence` | #3 | Seven subcommands, argument parser, JSON store | `e861a06` |
| `feature/tests-ci` | #4 | Tests, coverage gate, benchmark, three-OS CI matrix | `f540b75` |
| `feature/docs` | #5 | Report, architecture figure, PDF export | `aab0621` |
| `feature/release` | #6 | Branching record and the `v1.0` release | this pull request |

The four stages of the module brief are covered by the first four branches; #5 and #6 are
the documentation and release work that the submission needs but that the brief does not
name as a stage.

## Pull requests

Each stage is delivered as one pull request. The description states three things:

1. the change — what the branch adds;
2. the verification — the command that was run and its result;
3. the decision — why it was done this way rather than another way.

A pull request is merged only when `./gradlew clean build` passes on the branch head.
Merge method is a merge commit, so the history records both the stage commits and the
point at which the stage joined `main`.

Because this is an individual assignment there is no second reviewer: the review step
is the author reading the diff on the pull request page before merging, which is why
the description has to carry the reasoning. In the team assignment the same model is
used with a required approval instead of a self-review.

## Commits

Commits are stage-sized, never "wip" or "fix", and each message names the decision it
implements and the reason for it, so that `git log` reads as a narrative.

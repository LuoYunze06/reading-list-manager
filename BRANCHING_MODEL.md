# Branching model

The remote repository is the authoritative copy of all work. Local-only work is
undocumented and will not be assessed.

## Branches

- `main` — protected. Direct pushes are rejected by a branch protection rule; every
  change reaches `main` through a pull request. Force pushes and branch deletion are
  disabled.
- `feature/<stage-name>` — one branch per development stage, created from `main` when
  the stage begins and deleted after its pull request is merged.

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

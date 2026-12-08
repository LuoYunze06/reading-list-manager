# Reading List Manager

A Kotlin command-line application for tracking a personal reading list, built as
Assignment 1 (individual) for Software Development Tools.

The graded subject of this assignment is the toolchain around a single developer:
repository, build reproducibility, tests, static analysis and a history that a reviewer
can follow. The domain is deliberately small so that the tooling, not the feature list,
carries the evidence.

**Status: complete — `v1.0` released.** Seven feature branches were merged through pull
requests (see `BRANCHING_MODEL.md`), the report is `docs/REPORT.md`, and the submitted tag
`v1.0` points at the merge commit of the release pull request. This page describes the
state of `main`.

## Build and run

Prerequisites: `JAVA_HOME` must point at a JDK 17 installation. Gradle 8.10.2 itself
cannot be configured on a JDK 25 host (Kotlin 1.9.24 rejects Java 25), so the wrapper is
run on 17; the toolchain block pins the compiler to the same version and the foojay
resolver provisions JDK 17 where it is absent.

```bash
./gradlew clean build      # compile, analyse, test, verify coverage
```

The wrapper is committed (`gradlew`, `gradlew.bat`, `gradle/wrapper/`), so a clean clone
builds with no local Gradle. All dependency versions are pinned in `build.gradle.kts`; no
dynamic or `+` versions are used anywhere.

## Architecture

The code is split into three layers, and each one only talks to the layer below it:

- `domain` — `Book`, `ReadingStatus`, `ReadingList`, `BookIndexes`. Immutable values,
  no file or console access; refusals come back as `DomainError` values.
- `cli` — argument parsing, the seven commands, and the mapping from an outcome to a line
  of output and an `ExitCode`.
- `persistence` — the JSON file, the wire model and its `schemaVersion`.

Persistence guarantee: a save writes a temporary file and renames it over the target with
`ATOMIC_MOVE`, so an interrupted save leaves either the old file or the new one, never a
truncated one. Where the file system cannot rename atomically (some network shares and
container mounts) the code falls back to a plain replace, and the "never truncated"
guarantee does not hold there: the file is still written completely, but a crash during
the replace can leave it half written. A file that fails to parse is moved to
`books.json.corrupt-<millis>` rather than overwritten, because a corrupt file is still the
user's data.

## Releases

`v1.0` is the submitted version. The tag points at the merge commit of the release pull
request, and its GitHub Release carries `reading-list-manager-1.0.0.zip`, built by
`./gradlew distZip`. The tag is pushed as a tag rather than created in the web interface so
that the workflow runs on it: a release whose tag has never been built is a claim, not a
release.

## Report

The written report for the assignment is `docs/REPORT.md`, exported to PDF for submission; the
architecture figure it embeds is `docs/architecture.svg`. The report repeats the numbers on
this page rather than citing them loosely, so if the two ever disagree, the build is the
authority and the report is wrong.

The export is a script rather than a manual step, so the PDF can be regenerated instead of
edited by hand:

```bash
python docs/build_report.py --out report.pdf
```

## Repository layout

| Path | Purpose |
|---|---|
| `build.gradle.kts`, `settings.gradle.kts` | Build definition, pinned plugin and dependency versions |
| `gradle/wrapper/`, `gradlew`, `gradlew.bat` | Committed wrapper, so the build is self-contained |
| `config/detekt/detekt.yml` | Static-analysis configuration; `maxIssues: 0` |
| `BRANCHING_MODEL.md` | Branching model, pull-request rules, merge policy |
| `PROJECT_RECORD.md` | Stage-by-stage record of decisions and their reasons |
| `docs/REPORT.md`, `docs/architecture.svg` | The written report and its architecture figure |
| `.github/workflows/build.yml` | CI matrix: build, analysis, tests and gate on Linux, Windows and macOS |
| `src/main/kotlin/.../tools/Benchmark.kt` | The measurement harness behind the performance table |

## Use of AI assistance — the assistant was a tool, not the author

This submission is my work. A general-purpose AI assistant was used the way an IDE or a
formatter is used: I decided what to build, in what order, and what counted as done. The
assistant produced drafts on request; nothing reached `main` without my reading the diff,
running `./gradlew clean build` locally and accepting the result. Where a draft did not fit
I rejected it — I refused to split already-written code into retroactive commits, and
refused to have a second account approve my own pull requests, because either would have
made the history dishonest.

Concretely, the assistant drafted code, tests, build configuration and documentation prose
from requirements I set, and helped interpret error messages. The sequence of stages, the
branching model, the decision to gate coverage rather than only report it, the choice to
leave the store's write and rename failures untested and say so, the architecture figure,
the reading of the benchmark numbers and the toolchain reflection are mine. Every pull
request carries a review comment I wrote, and `PROJECT_RECORD.md` records each decision as
the stage was done, not afterwards.

Drafting is not authorship: selection, correction, verification and responsibility are
mine, and I can explain and defend any part of the code in the demonstration. Third-party
libraries are cited in `docs/REPORT.md` §14 and pinned in `build.gradle.kts`.

## Tests and analysis

| Suite | What it covers |
|---|---|
| `BookTest` | ISBN-10 and ISBN-13 check digits, rating bounds, tag normalisation, immutable updates |
| `ReadingStatusTest` | the lifecycle table, including the two terminal states |
| `ReadingListTest` | insertion order, the duplicate-ISBN rule in `add` and in `update`, re-indexing after an update |
| `BookIndexesTest` | the tag inverted index and the rating-ordered index, including removal |
| `ArgParserTest` | `--name value` vs `--name=value`, missing values, duplicates, unknown options |
| `CliTest` | every subcommand end to end: stdout, stderr, exit code, filters, sorting, a corrupt file |
| `BookStoreTest` | round trip, missing file, temporary files, quarantine, unknown schema version, an unreadable file |

Current numbers, from `./gradlew clean build`: **70 tests, no failures (one POSIX-only, skipped on Windows); line coverage 94.4%,
branch coverage 78.0%**. JaCoCo runs as part of `check` and fails the build below **0.85 line /
0.70 branch**, so the numbers are enforced, not reported. detekt (`config/detekt/detekt.yml`,
`maxIssues: 0`) reports nothing; the two rules that were suppressed in earlier stages were
removed rather than kept, and no `@Suppress` remains in the source.

The remaining uncovered branches are the failure paths in `BookStore` (a directory that
cannot be written, a move that fails). They are recorded in `PROJECT_RECORD.md` as untested
and why, instead of being covered by a test that would have to fake a broken file system.

### Performance

`./gradlew benchmark` builds 20,000 books and times the operations this README makes claims
about. Numbers from the development machine (Windows, JDK 17, after a 200-round warm-up):

| Operation | Time |
|---|---|
| insert 20,000 books | 70 ms total (3.5 µs per book) |
| `list --tag` | 34 µs per call, independent of list length |
| `search` (linear scan over titles) | 317 µs per call |
| `stats` (top three) | 1.6 µs per call |
| save 20,000 books | 116 ms |
| load 20,000 books | 154 ms |

The `stats` row is the result of a measurement, not a lucky number: the first run showed
3 ms per call because the rating index was flattened on every query and then cut down to three
entries. `topRatedIds(limit)` now stops at the limit (see `PROJECT_RECORD.md`, stage 4).

### Continuous integration

`.github/workflows/build.yml` runs `./gradlew build` on **Ubuntu, Windows and macOS** with
JDK 17 for every push to `main`, every pull request and every `v*` tag. The build is the
same contract as locally — compile, detekt, tests, coverage gate — so a failure here is a
failure a clean clone would also see. Test, coverage and detekt reports are uploaded per
operating system; the distribution zip is uploaded once, from Linux. A second job runs the
benchmark on Linux and records the numbers in the log.

## Roadmap

1. Build baseline — wrapper, pinned versions, toolchain, analysis and coverage wiring.
2. Domain model — books, lifecycle, tags, ratings and the two query structures.
3. Command-line interface and JSON persistence.
4. Test suite, coverage gate, benchmark and GitHub Actions matrix.
5. Documentation, CI workflow and the `v1.0` release.

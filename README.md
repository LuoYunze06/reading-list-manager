# Reading List Manager

A Kotlin command-line application for tracking a personal reading list, built as
Assignment 1 (individual) for Software Development Tools.

The graded subject of this assignment is the toolchain around a single developer:
repository, build reproducibility, tests, static analysis and a history that a reviewer
can follow. The domain is deliberately small so that the tooling, not the feature list,
carries the evidence.

**Status: stage 1 of 5 — build baseline.** The application itself lands in stages 2–5;
this page is extended at every stage, so it always describes the state of `main`.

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

## Repository layout

| Path | Purpose |
|---|---|
| `build.gradle.kts`, `settings.gradle.kts` | Build definition, pinned plugin and dependency versions |
| `gradle/wrapper/`, `gradlew`, `gradlew.bat` | Committed wrapper, so the build is self-contained |
| `config/detekt/detekt.yml` | Static-analysis configuration; `maxIssues: 0` |
| `BRANCHING_MODEL.md` | Branching model, pull-request rules, merge policy |
| `PROJECT_RECORD.md` | Stage-by-stage record of decisions and their reasons |

## Use of AI assistance

AI assistance (a general-purpose assistant) is used in this assignment for drafting code,
configuration and documentation prose, and for troubleshooting messages. Design
decisions, verification and final acceptance are the author's: every stage is built,
tested and read through before it is committed, and the author answers questions about
any part of it in the demonstration. This declaration follows the disclosure requirement
in the module brief; all third-party libraries are cited in the report and pinned in the
build file.

## Roadmap

1. Build baseline — wrapper, pinned versions, toolchain, analysis and coverage wiring.
2. Domain model — books, lifecycle, tags, ratings and the two query structures.
3. Command-line interface and JSON persistence.
4. Test suite, coverage gate and static-analysis clean-up.
5. Documentation, CI workflow and the `v1.0` release.

# Project record

Updated at the end of every stage. Decisions, the reason for each, and the verification
that was run are recorded here as the work proceeds; a record written afterwards would
not satisfy the requirement.

## Stage 1 — build baseline

- Repository: fresh remote with `main` protected. Direct pushes are rejected, so every
  stage arrives as a pull request. Reason: the first attempt at this assignment was
  delivered as a linear sequence of direct pushes, which left no review record and had
  to be disclosed as a gap in the report; the mechanism replaces the intention.
- Wrapper: Gradle 8.10.2 committed (`gradlew`, `gradlew.bat`,
  `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`).
  Reason: a clean clone on a laboratory machine must build without a local Gradle.
- Decision: pin the JVM toolchain to 17 and add the foojay resolver. Reason: the
  development host runs JDK 25, which Kotlin 1.9.24 cannot parse; the resolver
  provisions 17 where it is missing instead of relying on the host.
- Decision: pin every plugin and dependency version explicitly. Reason: a version range
  makes a clean-clone build non-reproducible; the failure would appear on the assessor's
  machine rather than here.
- Decision: add detekt in stage 1 with `maxIssues: 0`, and wire JaCoCo reporting now.
  Reason: the analysis and the report have to exist before there is code, otherwise the
  rules get relaxed to fit whatever was written.
- Verification: `./gradlew clean build` on the branch head — configuration succeeds,
  detekt runs with no findings, no tests yet (they arrive in stages 2–4).
- Pull request: `Establish reproducible build baseline` (stage 1).

## Stage 2 — domain model

- Decision: `Book` is immutable, and it is only reachable through `Book.create`, which
  validates and returns an `Outcome`. Reason: the command layer has to turn every refusal
  into a message and an exit code, so errors are values rather than exceptions escaping to
  the console.
- Decision: identity (`BookId`) is separate from the ISBN. Reason: an ISBN can be corrected
  without losing the entry's position in the list or, from stage 3, its notes.
- Decision: two indexes live in `BookIndexes` — a tag inverted index (a map of sets) and a
  rating-ordered index (a `TreeMap` of `TreeSet`). Reason: `list --tag` and `stats` would
  otherwise scan every book; both are covered by tests now and used by commands in stage 3.
- Decision: `update` removes the old entry from both indexes and adds the new one instead
  of diffing the changed fields. Reason: a partial update is how two indexes drift apart,
  and re-inserting costs nothing at this size.
- Decision: `FINISHED` and `ABANDONED` are terminal. Reason: `stats` reports what was read;
  a finished book that could return to `TO_READ` would make that count depend on the last edit.
- Decision: the coverage gate starts at 80% and rises to 85% in stage 4. Reason: the command
  layer arrives in stage 3 and pulls line coverage down before it is tested, so a gate fixed
  at the final number now would fail for the wrong reason.
- Verification: `./gradlew clean build` — 28 tests, no failures, line coverage 87.5%
  (branch 77.2%), detekt reports nothing, `jacocoTestCoverageVerification` passes at 0.80.
- Note: the working copy moved from a path containing Chinese characters to
  `C:\Users\admin\reading-list-manager`. Reason: the test worker could not load compiled
  test classes from the original path (a `ClassNotFoundException` for every class); the same
  tree builds and tests cleanly under an ASCII path.
- Pull request: `Add domain model with tag and rating indexes` (stage 2).

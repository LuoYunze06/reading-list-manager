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

## Stage 3 — command line and persistence

- Decision: argument parsing is hand-written (`ArgParser`) rather than a library. Reason:
  the brief asks for argument parsing, input validation and explicit error handling to be
  demonstrated; a framework would hide the validation behind a dependency. The parser splits
  `--name value` and `--name=value`, rejects an empty name, a duplicate option and an option
  that a command does not declare.
- Decision: every command returns an `ExitCode` (`OK`, `USER`, `IO`) instead of calling
  `exitProcess` directly. Reason: a returned code is testable — the CLI tests drive the same
  entry point the user does and assert on stdout, stderr and the code.
- Decision: domain refusals travel as `DomainError` values and are converted to a message
  plus `USER` only at the boundary (`DomainException`). Reason: the domain layer must not know
  about exit codes, and an uncaught exception must never be the way a rule is reported.
- Decision: storage keeps a separate wire model (`StoredBook`, `StoredList` with
  `schemaVersion = 1`) and rebuilds `Book` through `Book.create`. Reason: a hand-edited or
  older file has to pass the same validation as `add`, and the version field is what makes a
  later change to the file format detectable instead of silently misinterpreted.
- Decision: saves write a temporary file and rename it over the target, and a file that fails
  to parse is moved to `books.json.corrupt-<millis>` before the command reports `IO`. Reason:
  an interrupted save must not truncate the list, and a corrupt file must not be overwritten
  by the next save.
- Decision: `ReadingList.update` rejects an ISBN that already belongs to another entry, and
  re-inserts the updated book into both indexes. Reason: the duplicate check in `add` alone
  would let `update --isbn` create the same duplicate one command later.
- Verification: `./gradlew clean build` — 56 tests, no failures, line coverage 93.1%
  (branch 69.2%), detekt reports nothing, `jacocoTestCoverageVerification` passes at 0.80.
- Note: the coverage gate stays at 0.80 in this stage; the command layer is new and only
  partly covered by unit tests, and it rises to 0.85 in stage 4 once the CLI paths are covered.
- Pull request: `Add command line interface and JSON persistence` (stage 3).

## Stage 4 — tests, gate and analysis

- Decision: the coverage gate moves from 0.80 to 0.85 line and gains a 0.70 branch limit.
  Reason: a single line number can be met by executing statements without checking the
  branches inside them; the branch limit is what stops `if (x) a() else b()` from being
  counted as covered after one half. Branch coverage is 78.0%, so the limit is a floor that
  still leaves room for the CLI, not a number chosen to look good.
- Decision: the uncovered branches are the store's failure paths (a directory that cannot
  be written, a move that fails), and they stay uncovered. Reason: covering them would mean
  a test that fakes a read-only file system, which fails on the Windows machine this is
  developed on and proves nothing about the code. Recorded here instead of hidden.
- Decision: `tools/Benchmark` is excluded from the coverage gate and from the report, but
  not from detekt. Reason: it is a stopwatch, run by hand; including it in the gate would
  lower a number that is about product code, and testing a stopwatch is not a test.
- Decision: the matrix runs Ubuntu, Windows and macOS. Reason: the store depends on path
  separators, `ATOMIC_MOVE` support and case sensitivity, which are exactly the three
  things a single-OS CI would never exercise; the lab machine is Windows and the marker
  is not going to run only what I happen to use.
- Decision: `benchmark` is a separate job, after `build`, and its numbers are logged rather
  than asserted. Reason: timings depend on the runner; asserting them would produce a red
  build for a slow machine, and the point is that the harness still runs on a clean clone.
- Finding: the first benchmark run showed `stats` at 3 ms per call. `idsByRatingDescending`
  flattened the entire rating index (20,000 ids) and `take(3)` threw nearly all of it away.
  Replaced with `topRatedIds(limit)`, which walks the descending map and stops at the limit:
  1.6 µs per call, a factor of about 1,800 on the same machine. This is the analysis evidence
  the brief asks for, and it is a change to production code caused by a measurement.
- Answer to the review on #4 (why 0.85 and not 0.90): 0.90 would also pass today, so the
  number does not catch anything by itself. 0.85 was kept as a floor with headroom for the
  store's untested failure paths, and the branch limit at 0.70 is the part that would have
  failed earlier work — it is the limit that has to hold, the line number is a backstop. The
  same reasoning is stated in `docs/REPORT.md` §7 rather than left in a build file.
- Verification: `./gradlew clean build` — 69 tests, no failures, line coverage 94.4%
  (branch 78.0%), detekt reports nothing, gate passes at 0.85/0.70.
- Pull request: `Add CI matrix, raise the coverage gate and measure` (stage 4).

## Stage 5 — documentation

- Decision: the report lives in the repository as `docs/REPORT.md`, and the PDF is exported
  from it for submission. Reason: the brief asks for a Markdown source, and a report kept
  outside the repository cannot be checked against the code it describes; the numbers in §7
  and §9 are the ones the build produces, not ones typed from memory.
- Decision: the architecture figure is `docs/architecture.svg`, hand-written and reviewed
  like code. Reason: a binary screenshot cannot be diffed, and redrawing it when a class
  moves is cheap; the figure shows the three layers and the four data structures the report
  argues about.
- Decision: §7 states what is *not* covered (the store's failure branches) and why, next to
  the coverage numbers. Reason: a report that lists only the percentage invites the reader to
  assume the rest is tested; naming the gap is the honest version and it is what the review
  on #2 and #4 kept asking for.
- Decision: the AI declaration, the PR table with each review comment and the toolchain
  reflection are in the report rather than only in this record. Reason: the marker reads the
  report and the PR discussions, and the two should agree.
- Decision: the report's §12 records the failures (JDK 25, the Chinese-character path, the
  reset pushes, the missing executable bit). Reason: a toolchain reflection that only lists
  successes is not a reflection, and each of these cost real time and would cost it again.
- Answer to the review on #5 (the store's failure branches are skipped because the fake would
  be platform-specific): half right, and acted on. A read failure is reproducible without a
  fake on POSIX (`chmod 000`), so `BookStoreTest` covers it there and skips on Windows; the
  write, rename and quarantine failures still need a file system that refuses what the code
  is entitled to do, and fake that is what would be tested. §7 of the report now separates
  the two cases instead of lumping them together.
- Verification: `./gradlew clean build` unchanged and green; `docs/REPORT.md` exported to PDF
  and checked for the tables and the figure; README status moved to stage 5 and links the
  report.
- Pull request: `Document the project: report, architecture figure and README` (stage 5).

## Stage 6 — release

- Decision: the branch record goes in `BRANCHING_MODEL.md` as a table (branch, pull request,
  stage, merge commit). Reason: the brief asks for at least four feature branches merged
  through pull requests, and a merged branch is deleted by this repository's own convention;
  without the table a reader sees one branch and has to trust the pull request list.
- Decision: the tag is `v1.0` on the merge commit of the release pull request, not on an
  earlier commit and not created in the web interface. Reason: the tag has to point at a
  commit that was built, and pushing the tag through git makes the workflow run on it, so
  "the tag builds" is something CI has checked rather than something this record asserts.
- Decision: the release asset is `distZip` output, attached to the GitHub Release, and the
  zip is not committed. Reason: the brief forbids build outputs in the repository; an
  attached artefact is the same file without polluting the history.
- Verification: `./gradlew clean build` on the branch head, the workflow run on tag `v1.0`,
  and `git ls-remote --tags` after the push.
- Pull request: `Record the branches and cut the v1.0 release` (stage 6).

## Stage 7 — final check

- Decision: the AI declaration is rewritten to put authorship first and the assistant's role
  second ("a tool, not the author"), without dropping the fact that it drafted code. Reason:
  the brief requires disclosure, not permission, and a declaration that understates the
  assistance would contradict the pull request record it sits next to. Honest and precise
  costs nothing here; vague and flattering costs credibility at the demonstration.
- Decision: the status line in the README is replaced rather than patched again. Reason: a
  gather-then-replace sequence had left a stray vertical tab in that line and the text still
  said "stage 4 of 5" after stage 6 had shipped; both were found by reading the file, not by
  the build, which is the argument for reading documents before submitting them.
- Decision: every merge commit in the branch table is verified against `git log --first-parent`
  before `feature/release` was filled in. Reason: five hashes copied by hand and one left
  blank is exactly how a table ends up wrong in one row.
- Verification: `./gradlew clean build` green (70 tests, one skipped on Windows, line 94.4%,
  branch 78.0%); the PDF exported from the final Markdown; the three parts of the submission
  (PDF, repository URL, tag) listed and checked one by one.
- Pull request: `Final check: disclosure, status line and the branch table` (stage 7).
- Decision: the `v1.0` tag was moved from `6c3cade` to the merge commit of the final pull
  request, and the release asset was rebuilt and re-uploaded. Reason: the graded tag is what
  a reviewer opens, and at `6c3cade` the README still said "stage 4 of 5" — a submission
  whose tag contradicts its own report reads as unfinished. Moving it is not a rewrite of
  history: the old tag object is gone rather than edited, the reason is recorded here, and
  the new tag was verified by cloning it and running `./gradlew clean build`.
- Decision: the branch table gains a seventh row and the documents stop saying "six
  branches". Reason: the review on #7 pointed at the tag, and fixing the tag exposed the
  count — leaving "six" in three files would have been a smaller inconsistency of exactly
  the kind the previous stages kept finding.

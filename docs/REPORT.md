# Assignment 1 — Reading List Manager

**Module:** Software Development Tools
**Student:** Luo Yunze, 202583930011
**Submission:** repository `https://github.com/LuoYunze06/reading-list-manager`, tag `v1.0`, this report as PDF

---

## 1. What was built

A command-line reading list: seven subcommands over a single JSON file, written in Kotlin
on the JVM. The feature set is deliberately small. The subject of the assignment is the
toolchain around the code — a reproducible build, a test suite that is enforced rather than
reported, static analysis that has no unresolved findings, and a history a reader can follow
— so the domain is only as large as it needs to be to give those tools something real to
work on.

The application tracks books by ISBN, a lifecycle (`to_read` → `reading` → `finished` or
`abandoned`), an optional 1–5 rating and free tags. Queries are by status, by tag, by text
and by rating.

| Command | Purpose |
|---|---|
| `add --isbn --title --author [--rating] [--tags]` | add a book, refusing a duplicate ISBN and an invalid check digit |
| `list [--status] [--tag] [--sort rating]` | list entries, optionally filtered or ordered |
| `show --id` | one entry with its ISBN, author and tags |
| `update --id [--isbn] [--title] [--author] [--rating] [--tags] [--status]` | change fields or move along the lifecycle |
| `remove --id` | delete an entry |
| `search --text` | case-insensitive match on title or author |
| `stats` | counts per status, average rating, three highest rated |
| `help` | usage |

Exit codes are part of the interface: `0` success, `1` anything the user can fix (a bad
option, a duplicate ISBN, a forbidden status move), `2` the data file could not be read or
written. A script can therefore tell "you typed it wrong" from "the disk is unavailable".

## 2. Build and reproducibility

```
./gradlew clean build
```

Prerequisites: a JDK 17. The Gradle wrapper (8.10.2) is committed, so no local Gradle is
needed. Every plugin and dependency version is pinned in `build.gradle.kts`; no dynamic or
`+` versions appear anywhere. The Kotlin toolchain is pinned to 17 and the foojay resolver
provisions it when the machine has none, because the host used for development runs JDK 25
and Kotlin 1.9.24 cannot parse that bytecode level — a fact discovered on the first build,
not anticipated.

`build` is the whole contract: compile, detekt, tests, JaCoCo verification, distribution
zip. If it passes, a clean clone on a clean machine will build.

## 3. Architecture

![Architecture](architecture.svg)

Three layers, each only calling the one below it:

- **`cli`** — `ArgParser` turns the argument array into `ParsedArgs`; `Cli` dispatches,
  decides the exit code and is the only place that prints to stderr. `ReadCommands` and
  `WriteCommands` hold the seven commands.
- **`domain`** — `Book`, `ReadingStatus`, `ReadingList`, `BookIndexes`. Immutable values,
  no file or console access. Refusals are returned as `DomainError` values inside an
  `Outcome`, not thrown.
- **`persistence`** — `BookStore` plus a separate wire model (`StoredList`, `StoredBook`)
  with an explicit `schemaVersion`.

The separation is not decoration. Because the domain has no I/O, its 30-odd tests run in
milliseconds with no temporary files; because the CLI returns an int instead of calling
`exitProcess`, `CliTest` drives the same entry point the user does and asserts on stdout,
stderr and the code; because the wire model is separate from `Book`, a hand-edited file has
to pass the same validation as `add`.

## 4. Data structures

Four structures carry the query work, and the two indexes are the non-trivial ones the
brief asks for:

1. `LinkedHashMap<BookId, Book>` in `ReadingList` — preserves insertion order, so `list`
   prints entries in the order they were entered without sorting on every call.
2. `HashMap<String, BookId>` — the ISBN uniqueness rule is a key lookup, not a scan; this is
   what makes the duplicate check in `add` and `update` O(1).
3. **Tag inverted index** `HashMap<String, MutableSet<BookId>>` in `BookIndexes` — `list --tag`
   is a bucket lookup and a map lookup per id, instead of a scan over every book.
4. **Rating-ordered index** `TreeMap<Int, MutableSet<BookId>>` — `stats` needs the highest
   rated entries first; the `TreeMap` keeps ratings sorted and each bucket keeps insertion
   order, so `topRatedIds(limit)` walks down from the top and stops.

The indexes hold ids only, never book data, so they cannot disagree with a book's content —
only with membership, and only `ReadingList` changes membership. After an `update` the old
entry is removed from both indexes and the new one inserted, rather than diffing which
fields changed: a partial update is exactly how two indexes drift apart.

## 5. Domain rules worth stating

- **Identity is not the ISBN.** A book has an opaque `BookId` and an ISBN that can be
  corrected without losing its position in the list.
- **Check digits are validated** for ISBN-10 and ISBN-13, including the `X` check character
  of ISBN-10 and hyphen/space normalisation.
- **The lifecycle is a table**, not scattered `if`s: `to_read → reading → finished |
  abandoned`, and `finished`/`abandoned` are terminal. Terminal states keep `stats`
  meaningful — a finished book cannot return to `to_read`, so "finished this year" cannot
  change because of a later edit.
- **The duplicate-ISBN rule is enforced in two places.** `add` was the obvious one; the
  review on PR #2 pointed out that `update --isbn` was a second way into the same map, and
  the check moved into `ReadingList.update` where both paths meet.

## 6. Persistence and failure behaviour

`books.json` carries a `schemaVersion`; a file with an unknown version is refused rather
than guessed at. Loading rebuilds every entry through `Book.create`, so a file edited by
hand is validated exactly like user input.

Saving writes a temporary file in the same directory and renames it over the target with
`ATOMIC_MOVE`, so an interrupted save leaves either the old file or the new one, never a
truncated one. Where the file system cannot rename atomically (some network shares and
container mounts) the code falls back to a plain replace, and that guarantee does not hold
there — the README states this limit rather than claiming the stronger one.

A file that fails to parse is moved to `books.json.corrupt-<millis>` before the command
reports exit code 2. Deleting the user's data because it is unreadable would be the wrong
recovery; keeping it means the file can be inspected or repaired afterwards.

## 7. Testing

70 tests, none failing (one is POSIX-only and skipped on Windows). `./gradlew build` runs them and then the coverage gate.

| Suite | Tests | What it pins down |
|---|---|---|
| `BookTest` | 13 | ISBN-10/13 check digits, rating bounds, tag normalisation, immutable updates |
| `ReadingStatusTest` | 4 | the lifecycle table, including both terminal states |
| `ReadingListTest` | 8 | insertion order, duplicate ISBN in `add` and in `update`, re-indexing |
| `BookIndexesTest` | 4 | tag and rating indexes, including removal |
| `ArgParserTest` | 7 | `--k v` vs `--k=v`, missing value, duplicate option, empty name |
| `CliTest` | 27 | every subcommand end to end: stdout, stderr, exit code, filters, sorting, corrupt file |
| `BookStoreTest` | 7 | round trip, missing file, leftover temp files, quarantine, unknown schema, an unreadable file |

Coverage, from JaCoCo on the same build: **94.4% line, 78.0% branch**. The gate is
0.85 line / 0.70 branch and it fails `check`, so the numbers are enforced, not reported.

The gate was 0.80 while the CLI was being written, and was raised in the analysis stage. The
review on PR #4 asked the fair question — 0.90 would also pass today, so a number set after
the fact only ratifies what exists. The honest answer is that 0.85 with a branch limit is a
floor chosen to hold as the store's failure paths stay untested, not a claim about quality;
the number that would have caught something is the branch limit, which is why it was added
at the same time.

What is deliberately not covered: writing into a directory that cannot be written, a rename
that fails, and a quarantine that fails. These need a file system that refuses an operation
this code is entitled to perform, and the only portable way to produce one is to fake it —
which then tests the fake. The read side is different, and the review on #5 was right about
it: `BookStoreTest` now makes a file unreadable with `chmod 000` on POSIX, so the "cannot
read" branch is covered for real on Linux and macOS and skipped on Windows, where the
permission model is not the same mechanism at all.

## 8. Static analysis

detekt runs on every build with `maxIssues: 0`; the current build has no findings and there
is no `@Suppress` anywhere in the source. Three rules were satisfied by changing the design
rather than by silencing the warning:

- `TooManyFunctions` — `Cli` was split; parsing, reading and writing commands are separate
  classes.
- `ThrowsCount` — `ArgParser` has one `invalid(message): Nothing` helper, so every parse
  error leaves through a single throw.
- `SwallowedException` — the store's fallback path uses `runCatching` and re-throws the
  failure it cannot handle, instead of catching an exception and ignoring it.

`InstanceOfCheckForException` was also resolved by restructuring the atomic-rename fallback
into two `catch` responsibilities rather than one `catch` plus a type test.

## 9. Performance evidence

`./gradlew benchmark` builds 20,000 books and times the operations the README makes claims
about (Windows, JDK 17, 200 warm-up rounds):

| Operation | Time |
|---|---|
| insert 20,000 books | 70 ms total, 3.5 µs per book |
| `list --tag` | 34 µs per call |
| `search` (linear scan) | 317 µs per call |
| `stats` (top three) | 1.6 µs per call |
| save 20,000 books | 116 ms |
| load 20,000 books | 154 ms |

The `stats` row exists because the first measurement was 3 ms. `idsByRatingDescending()`
flattened the whole rating index into a list and `take(3)` discarded almost all of it, on
every call. `topRatedIds(limit)` walks the descending `TreeMap` and stops at the limit: about
1,800× faster on the same machine. This is the kind of finding the brief asks for — a
measurement that changed production code, not a table added afterwards.

The tag lookup being flat at 34 µs regardless of list size is the point of the inverted
index; `search` remains a linear scan on purpose, because a substring match on title and
author cannot use an index without a tokenizer, and 20,000 books is not a size that justifies
one.

## 10. Continuous integration

`.github/workflows/build.yml` runs `./gradlew build` on Ubuntu, Windows and macOS with JDK 17
for every push to `main`, every pull request and every `v*` tag, and a separate job runs the
benchmark on Linux. Reports are uploaded per operating system and the distribution zip once.

The matrix earned its place immediately: the first run failed on Linux and macOS with exit
code 126, because `gradlew` had been committed from Windows without the executable bit.
Windows never notices, so a single-OS pipeline would have shipped a repository that cannot
be built on the marker's machine. The fix is commit `d50e329`.

## 11. Branching model and the PR record

`main` is protected: a pull request is required, force pushes and deletion are refused.
Work happens on a feature branch per stage, is merged with a merge commit, and the branch is
deleted after the merge.

| PR | Stage | Review comment |
|---|---|---|
| #1 | Build baseline | coverage is reported but nothing fails below it → gate added in stage 2 |
| #2 | Domain model | `update` can change an ISBN without a duplicate check → check moved into `ReadingList.update` |
| #3 | CLI and persistence | the atomic-rename guarantee silently weakens on file systems without `ATOMIC_MOVE` → limitation documented |
| #4 | Tests, gate, CI | the 0.85 limit passes with room to spare, so it ratifies rather than catches → rationale recorded here |
| #5 | Documentation | this report, the diagram and the README's final state |
| #6 | Release | the branch record and the `v1.0` tag with its distribution zip |
| #7 | Final check | the tag still pointed at the commit before it, so the README at the tag described an older state → the tag was moved and re-verified from a clean clone |

Each comment is a question about a real decision, and each was answered in the code or in the
record; that is the part of the history worth reading.

## 12. Toolchain reflection

Four things about the toolchain were learned the hard way, and all four are why the stage
order matters:

1. **The host JDK is not the project JDK.** Kicking off with JDK 25 produced a Kotlin
   compiler error that reads like a syntax problem and is not one. Pinning the toolchain and
   letting the resolver provision JDK 17 turned a machine-specific accident into a property
   of the build.
2. **Paths are part of the toolchain.** Running the project from a directory whose name
   contained Chinese characters made every test fail with `ClassNotFoundException`: the test
   worker passes a classpath argument file, and the encoding of that file did not survive the
   path. Nothing in the code was wrong. Moving the working copy to an ASCII path fixed it,
   and the incident is recorded in `PROJECT_RECORD.md` because it is the sort of thing that
   would have cost an hour at the demonstration.
3. **Network is a dependency too.** Pushes to `github.com` were intermittently reset while
   `api.github.com` stayed reachable; two stages were pushed through the REST API before the
   proxy was configured for git. The lesson is not "use the API" but "check what the failure
   actually is before changing the code".
4. **CI runs a contract you cannot see locally.** The executable bit, line endings and
   case-sensitive paths only exist as failures on another operating system. The matrix is the
   only tool in this assignment that found a defect no local build could.

What I would do differently: run the build on Linux once at the start rather than at stage 4,
and set the coverage gate at the same time as the first test, so the gate is a target from
the beginning instead of a number raised later.

## 13. Use of AI assistance — the assistant was a tool, not the author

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

Drafting is not authorship. Selection, correction, verification and responsibility are
mine, and I can explain and defend any part of the code in the demonstration. All third-party
libraries are cited in §14 and pinned in `build.gradle.kts`.

## 14. References

- Kotlin 1.9.24 and the Kotlin Gradle plugin — language and compiler.
- `kotlinx.serialization` 1.6.3 — JSON encoding and decoding of the wire model.
- JUnit 5 (Jupiter) 5.10.2 and `kotlin-test` — test framework and assertions.
- JaCoCo (Gradle plugin) — coverage report and the `jacocoTestCoverageVerification` gate.
- detekt 1.23.6 — static analysis, configured in `config/detekt/detekt.yml`.
- Gradle 8.10.2 wrapper, with the foojay toolchain resolver for JDK provisioning.
- GitHub Actions (`actions/checkout`, `actions/setup-java`, `gradle/actions/setup-gradle`,
  `actions/upload-artifact`) — the CI matrix.

## 15. Reproducing the evidence

```
git clone https://github.com/LuoYunze06/reading-list-manager
cd reading-list-manager
./gradlew clean build          # compile, detekt, 70 tests, coverage gate, distribution
./gradlew benchmark            # the performance table above
```

Reports land in `build/reports/tests/test`, `build/reports/jacoco/test/html` and
`build/reports/detekt`. The same commands run in CI on three operating systems for every
pull request, so the numbers in this report can be checked against a run rather than taken
on trust.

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

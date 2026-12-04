// Build baseline for the reading-list manager.
// Stage 1 of 5. The application plugin is added in stage 3, once there is an
// entry point to run; everything here is what a clean clone needs to configure
// and verify without a local Gradle or JDK installation.

plugins {
    kotlin("jvm") version "1.9.24"
    kotlin("plugin.serialization") version "1.9.24"
    application
    jacoco
    id("io.gitlab.arturbosch.detekt") version "1.23.6"
}

application {
    mainClass.set("io.github.luoyunze.readinglist.MainKt")
}

group = "io.github.luoyunze"
version = "1.0.0"

// Pin the toolchain instead of inheriting the host JDK: the development host runs
// JDK 25, which Kotlin 1.9.24 cannot parse. JDK 17 is the module's target, and the
// foojay resolver in settings.gradle.kts provisions it where it is missing.
kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    // Same scope as the gate below, so the published numbers and the enforced numbers agree.
    classDirectories.setFrom(
        files(
            classDirectories.files.map { directory ->
                fileTree(directory) { exclude("io/github/luoyunze/readinglist/tools/**") }
            }
        )
    )
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

// A report on its own is documentation; this turns the numbers into a gate that fails
// `check`. Line coverage was 0.80 while the command layer was still being written; it is
// raised here, in the analysis stage, once the CLI paths are covered. The branch limit is
// lower on purpose: the remaining uncovered branches are the "cannot happen" paths in the
// store (a read-only directory, a move that fails), which are recorded instead of faked.
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    // The measurement harness in `tools` is run by hand (`./gradlew benchmark`) and has no
    // test of its own; keeping it in the gate would mean testing a stopwatch. It is still
    // analysed by detekt and still appears in the report.
    classDirectories.setFrom(
        files(
            classDirectories.files.map { directory ->
                fileTree(directory) { exclude("io/github/luoyunze/readinglist/tools/**") }
            }
        )
    )
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.85".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = "0.70".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

detekt {
    config.setFrom(files("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    parallel = true
}

// Evidence for the performance claims in the README. Kept out of `check`: it takes a few
// seconds and its numbers depend on the machine, so it is run on purpose, not on every build.
tasks.register<JavaExec>("benchmark") {
    group = "verification"
    description = "Times insert, tag lookup, search and save/load over 20,000 books."
    mainClass.set("io.github.luoyunze.readinglist.tools.BenchmarkKt")
    classpath = sourceSets["main"].runtimeClasspath
}

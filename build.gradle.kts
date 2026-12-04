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
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

// A report on its own is documentation; this turns the number into a gate that fails
// `check`. Raised from 0.80 to 0.85 in the analysis stage, once the command layer exists.
tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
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

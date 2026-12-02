// Build baseline for the reading-list manager.
// Stage 1 of 5. The application plugin is added in stage 3, once there is an
// entry point to run; everything here is what a clean clone needs to configure
// and verify without a local Gradle or JDK installation.

plugins {
    kotlin("jvm") version "1.9.24"
    jacoco
    id("io.gitlab.arturbosch.detekt") version "1.23.6"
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

detekt {
    config.setFrom(files("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    parallel = true
}

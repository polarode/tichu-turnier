import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.jpa) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management) apply false
}

subprojects {
    group = "turnier"
    version = "0.0.1"

    repositories {
        mavenCentral()
    }

    plugins.withId("org.jetbrains.kotlin.jvm") {
        extensions.configure<KotlinJvmProjectExtension> {
            jvmToolchain(21)
            compilerOptions {
                freeCompilerArgs.add("-Xjsr305=strict")
            }
        }
    }

    // Pin resolved dependency versions in each module's gradle.lockfile so Trivy (CVE scan +
    // CycloneDX SBOM in .github/workflows/security.yml) sees the full transitive
    // tree. Regenerate after dependency changes: ./gradlew :turnier:dependencies --write-locks
    dependencyLocking {
        lockAllConfigurations()
    }

    tasks.withType<Test> {
        useJUnitPlatform()

        // Testcontainers needs the Docker endpoint; on macOS it is not at the Linux
        // default the probe tries, so hand it the socket explicitly.
        environment["DOCKER_HOST"] = System.getenv("DOCKER_HOST") ?: "unix:///var/run/docker.sock"
    }
}

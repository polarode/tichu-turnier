plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

group = "mittag"

// Same Testcontainers version as turnier (gradle/libs.versions.toml): its docker-java
// negotiates with Docker Engine 29.
ext["testcontainers.version"] = libs.versions.testcontainers.get()

dependencies {
    implementation(libs.spring.boot.starter.web)
    // GET /api/health readiness check.
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.jackson.module.kotlin)
    // Pure Tichu scoring rules (backend/tichu-core), used by the mittag.tichu game package.
    implementation(project(":tichu-core"))
    // Session-cookie auth mechanics shared with other apps (backend/auth-core, package auth).
    implementation(project(":auth-core"))
    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.resttestclient)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.kotlin.test.junit5)
    // Architecture boundary test (mittag ADR 0003): core depends on no game, game packages only on core.
    testImplementation(libs.archunit.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.bootJar {
    // Fixed name so the Docker image can copy it without knowing the version.
    archiveFileName = "app.jar"
}

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

group = "turnier"

// Spring Boot 3.4 manages Testcontainers 1.20.x, whose docker-java cannot talk to
// Docker Engine 29 (the engine answers with 400). 1.21.x fixed the negotiation.
// The version lives in gradle/libs.versions.toml.
ext["testcontainers.version"] = libs.versions.testcontainers.get()

dependencies {
    implementation(libs.spring.boot.starter.web)
    // GET /health readiness check for the deploy target.
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.jackson.module.kotlin)
    // Pure Tichu scoring rules (backend/tichu-core); turnier wraps them in GameScoring.
    implementation(project(":tichu-core"))
    // Session-cookie auth mechanics shared with other apps (backend/auth-core, package auth).
    implementation(project(":auth-core"))
    // The persistence adapter reads PostgreSQL-specific server error details (unique
    // constraint races) but must not hard-depend on the driver at runtime; it is already
    // a runtime dependency below.
    compileOnly(libs.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.resttestclient)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.bootJar {
    // Fixed name so the Docker image can copy it without knowing the version.
    archiveFileName = "app.jar"
}

// Optional SPA bundle, e.g. `./gradlew :turnier:build -PspaDist=../frontend/apps/turnier/dist`
// (relative to backend/). The dist replaces the tracked placeholder under static/ in the
// boot jar only, so the tests keep running against the placeholder.
val spaDist = providers.gradleProperty("spaDist")

tasks.bootJar {
    if (spaDist.isPresent) {
        // Matches the placeholder from the resources dir; the dist's paths have no static/ prefix.
        exclude("static/**")
        from(rootProject.file(spaDist.get())) {
            into("BOOT-INF/classes/static")
        }
    }
}

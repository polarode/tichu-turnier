plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "auth"

// Reusable session-cookie auth mechanics for the app modules. Plain classes only: each app
// wires them in its own @Configuration. Spring versions come from the Spring Boot BOM, since
// this module does not apply the Boot plugin.
dependencies {
    implementation(platform(libs.spring.boot.dependencies))

    // Types of the public API: ResponseCookie and the token/hasher constructors (spring-web,
    // spring-security-crypto) and OncePerRequestFilter (spring-web, spring-security-web).
    api(libs.spring.web)
    api(libs.spring.security.web)
    api(libs.spring.security.crypto)

    // The servlet API is provided by the container of each app (Tomcat via spring-boot-starter-web).
    compileOnly(libs.jakarta.servlet.api)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.spring.test)
    testImplementation(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}

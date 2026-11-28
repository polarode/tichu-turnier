plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "tichu.rules"

// Pure Kotlin: no Spring, no Jackson. The only runtime dependency is the Kotlin stdlib.
dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}

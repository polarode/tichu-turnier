# Build stage: compile the turnier boot jar with Gradle (version matches the wrapper).
FROM gradle:9-jdk21 AS build
WORKDIR /app
COPY settings.gradle.kts build.gradle.kts ./
COPY gradle/libs.versions.toml ./gradle/
COPY turnier/build.gradle.kts turnier/gradle.lockfile ./turnier/
COPY turnier/src ./turnier/src
RUN gradle :turnier:bootJar --no-daemon

# Runtime stage: JRE only, the boot jar plus nothing else.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/turnier/build/libs/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

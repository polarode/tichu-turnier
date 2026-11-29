# Runtime-only image for mittag: the boot jar is built beforehand.
#
#   cd backend && ./gradlew :mittag:build
#   docker build -t mittag-backend mittag
#
# Built and pushed by .github/workflows/mittag-backend-image.yml. The build context is
# backend/mittag; its .dockerignore lets only build/libs/app.jar through.
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY build/libs/app.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- "http://localhost:${PORT:-8080}/api/health" || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]

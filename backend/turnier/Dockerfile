# Runtime-only image for turnier: the boot jar (SPA included) is built beforehand.
#
#   cd backend && ./gradlew :turnier:build -PspaDist=../frontend/apps/turnier/dist
#   docker build -t tichu-turnier turnier
#
# The build context is backend/turnier; its .dockerignore lets only build/libs/app.jar through.
# See deploy/README.md for running the image.
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY build/libs/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

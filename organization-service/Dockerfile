# syntax=docker/dockerfile:1.7
# Build context is the repository root: the build needs the parent pom and every library module.
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests -pl organization-service -am package

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build --chown=app:app /workspace/organization-service/target/*.jar app.jar
RUN mkdir -p /app/logs && chown app:app /app/logs
USER app
EXPOSE 8081
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
# sh -c so that JAVA_OPTS is expanded; exec so the JVM receives SIGTERM.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

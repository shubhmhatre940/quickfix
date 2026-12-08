# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Copy backend wrapper & build definition plus monorepo Flyway migrations
COPY backend/spring-boot/.mvn backend/spring-boot/.mvn
COPY backend/spring-boot/mvnw backend/spring-boot/pom.xml backend/spring-boot/
COPY backend/spring-boot/config backend/spring-boot/config
COPY database/migrations database/migrations
COPY backend/spring-boot/src backend/spring-boot/src

WORKDIR /workspace/backend/spring-boot
RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S quickfix && adduser -S quickfix -G quickfix
WORKDIR /app

COPY --from=build /workspace/backend/spring-boot/target/quickfix-backend-*.jar /app/app.jar
RUN chown -R quickfix:quickfix /app

USER quickfix
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

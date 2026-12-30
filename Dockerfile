FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY mvnw ./
COPY .mvn .mvn
COPY pom.xml ./
COPY config config
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN apk --no-cache upgrade && addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=build /workspace/target/*.jar /app/app.jar
RUN mkdir -p /app/data/backups && chown -R appuser:appgroup /app

USER appuser
ENV SERVER_ADDRESS=0.0.0.0
ENV APP_BACKUP_DIR=/app/data/backups
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=20s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

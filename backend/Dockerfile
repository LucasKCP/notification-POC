FROM gradle:8.10.2-jdk21-alpine AS build

WORKDIR /workspace

COPY backend/build.gradle backend/settings.gradle backend/gradle.properties /workspace/backend/
COPY backend/gradle /workspace/backend/gradle
COPY backend/gradlew backend/gradlew.bat /workspace/backend/

WORKDIR /workspace/backend
RUN chmod +x gradlew

COPY backend/src /workspace/backend/src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=build /workspace/backend/build/libs/*.jar /app/app.jar

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
  CMD wget -q -O - http://127.0.0.1:8080/actuator/health/readiness | grep -q '"status":"UP"' || exit 1

USER spring

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-jar", "/app/app.jar"]

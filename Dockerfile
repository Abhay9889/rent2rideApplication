# Stage 1: Build the application (Java 17 target per pom.xml)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Create the runtime environment
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/renteridee-backend-1.0.0.jar app.jar
EXPOSE 8080
# Render free containers have ~512MB RAM — cap the JVM heap to a safe share so
# the container is not OOM-killed under load.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"
# Always run the env-var-driven prod profile in containers: PAYMENTS_TEST_MODE
# defaults to false, the webhook stays closed until RAZORPAY_WEBHOOK_SECRET is
# set, and DB/Redis/CORS env vars set on Render are always honored.
ENV SPRING_PROFILES_ACTIVE=prod
# PORT is injected by the platform (server.port=${PORT:8080}); Render also sets it.
ENTRYPOINT ["java", "-jar", "app.jar"]

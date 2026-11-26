# Stage 1: Build application
FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

# 1. Copy only pom.xml first to leverage Docker layer caching
COPY pom.xml .

# 2. Download dependencies and plugins with exponential backoff
# This waits 30s, 60s, 90s, etc., giving Maven Central time to reset the rate limit
RUN for i in 1 2 3 4 5; do \
      echo "Attempt $i: Downloading dependencies and plugins..."; \
      if mvn -B dependency:go-offline dependency:resolve-plugins; then \
        echo "Dependencies downloaded successfully."; \
        break; \
      else \
        WAIT_TIME=$((i * 30)); \
        echo "Attempt $i failed. Waiting $WAIT_TIME seconds before retry..."; \
        sleep $WAIT_TIME; \
      fi; \
    done

# 3. Copy source code (changes here won't invalidate the dependency cache above)
COPY src ./src

# 4. Build the application (with a lightweight retry just in case)
RUN for i in 1 2 3; do \
      if mvn -B package -DskipTests; then \
        echo "Build successful."; \
        break; \
      else \
        echo "Build attempt $i failed, retrying in 30s..."; \
        sleep 30; \
      fi; \
    done

# Stage 2: Runtime
FROM eclipse-temurin:17-jre

WORKDIR /app

# Copy the built jar from the build stage
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

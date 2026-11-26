# Stage 1: Build application
FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

# 1. Copy only pom.xml first to leverage Docker layer caching
COPY pom.xml .

# 2. Download dependencies and plugins with exponential backoff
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

# 3. Copy source code
COPY src ./src

# 4. Build the application with PROPER failure handling
RUN for i in 1 2 3; do \
      if mvn -B clean package -DskipTests; then \
        echo "Build successful."; \
        exit 0; \
      else \
        echo "Build attempt $i failed, retrying in 30s..."; \
        sleep 30; \
      fi; \
    done; \
    echo "Build failed after 3 attempts. Halting deployment."; \
    exit 1

# Stage 2: Runtime
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

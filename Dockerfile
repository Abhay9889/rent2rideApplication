
# Stage 1: Build application
FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .

# Download dependencies with retry
RUN for i in 1 2 3 4 5; do \
    mvn -B dependency:go-offline && break || sleep 15; \
    done

COPY src ./src

RUN mvn -B clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

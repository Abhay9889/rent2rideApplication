# syntax=docker/dockerfile:1.7

# Stage 1: Build
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

# Use Google's mirror of Maven Central to avoid 429s
RUN mkdir -p /root/.m2 && cat > /root/.m2/settings.xml <<'EOF'
<settings>
  <mirrors>
    <mirror>
      <id>google-maven-central</id>
      <name>Google Maven Central mirror</name>
      <url>https://maven-central.storage-download.googleapis.com/maven2/</url>
      <mirrorOf>central,maven-central</mirrorOf>
    </mirror>
  </mirrors>
</settings>
EOF

ENV MAVEN_OPTS="-Dmaven.wagon.http.retryHandler.count=5 \
 -Dmaven.wagon.httpconnectionManager.ttlSeconds=25"

# Dependencies layer (cached unless pom.xml changes)
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2/repository \
    mvn -B dependency:go-offline

# Build
COPY src ./src
RUN --mount=type=cache,target=/root/.m2/repository \
    mvn -B clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

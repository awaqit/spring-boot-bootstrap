# ===== Build stage =====
FROM gradle:8.11.1-jdk21 AS builder
WORKDIR /home/gradle/project

# Copy only build files first (better layer caching)
COPY build.gradle settings.gradle gradlew gradlew.bat ./
COPY gradle ./gradle

# Download dependencies (cacheable)
RUN ./gradlew --no-daemon dependencies

# Copy source
COPY src ./src

# Build
RUN ./gradlew --no-daemon clean bootJar

# ===== Run stage =====
FROM eclipse-temurin:21-jre
WORKDIR /app

# Create non-root user
RUN useradd -r -u 10001 appuser
USER appuser

# Copy jar
COPY --from=builder /home/gradle/project/build/libs/*.jar /app/app.jar

EXPOSE 8080

# JVM defaults suitable for containers
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75.0","-Djava.security.egd=file:/dev/./urandom","-jar","/app/app.jar"]

# Build stage: compile the Spring Boot fat jar with Maven + JDK 21.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY backend/pom.xml .
COPY backend/src src
RUN mvn -q -DskipTests package

# Runtime stage: minimal JRE image.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 markethub && mkdir -p /app/data/contracts && chown -R markethub /app
USER markethub
COPY --from=build /workspace/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

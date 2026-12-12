# Construction
FROM maven:3.9-eclipse-temurin-17 AS construction
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
# Les tests tournent hors Docker (le test de contrat lit ../../contracts).
RUN mvn -q -B package -DskipTests

# Exécution
FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home patients
WORKDIR /app
COPY --from=construction /app/target/patients.jar app.jar
USER patients
EXPOSE 8081
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fs http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

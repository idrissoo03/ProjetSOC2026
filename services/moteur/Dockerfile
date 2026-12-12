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
RUN useradd --system --no-create-home moteur
WORKDIR /app
COPY --from=construction /app/target/moteur.jar app.jar
USER moteur
EXPOSE 8085
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=5 \
  CMD curl -fs http://localhost:8085/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

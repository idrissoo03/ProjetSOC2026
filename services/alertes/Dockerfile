# Contexte de build : la racine du dépôt
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY services/alertes services/alertes
RUN mvn -q -f services/alertes/pom.xml package -DskipTests

FROM eclipse-temurin:17-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /app/services/alertes/target/alertes-*.jar /app.jar
EXPOSE 8083
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fs http://localhost:8083/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app.jar"]

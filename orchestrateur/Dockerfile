# Contexte de build : la racine du dépôt (les classes JAXB sont générées depuis contracts/soap/rdv.xsd).
#   docker build -f orchestrateur/Dockerfile .
FROM maven:3.9-eclipse-temurin-17 AS construction
WORKDIR /app
COPY contracts/soap contracts/soap
COPY contracts/grpc contracts/grpc
COPY orchestrateur/pom.xml orchestrateur/pom.xml
RUN mvn -q -B -f orchestrateur/pom.xml dependency:go-offline
COPY orchestrateur/src orchestrateur/src
# Les tests tournent hors Docker (le test du contrat GraphQL lit ../contracts).
RUN mvn -q -B -f orchestrateur/pom.xml package -DskipTests

FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home orchestrateur
WORKDIR /app
COPY --from=construction /app/orchestrateur/target/orchestrateur.jar app.jar
USER orchestrateur
EXPOSE 8090
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fs http://localhost:8090/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

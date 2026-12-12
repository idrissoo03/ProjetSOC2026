# Contexte de construction : la racine du dépôt (pour lire contracts/grpc).
#   docker build -f services/constantes/Dockerfile -t hopital/constantes .

# Construction : même arborescence que le dépôt, pour que ../../contracts/grpc soit trouvé.
FROM maven:3.9-eclipse-temurin-17 AS construction
WORKDIR /src
COPY services/constantes/pom.xml services/constantes/pom.xml
RUN mvn -q -B -f services/constantes/pom.xml dependency:go-offline
COPY contracts/grpc contracts/grpc
COPY services/constantes/src services/constantes/src
RUN mvn -q -B -f services/constantes/pom.xml package -DskipTests

# Exécution
FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home constantes
WORKDIR /app
COPY --from=construction /src/services/constantes/target/constantes.jar app.jar
USER constantes
# 9090 : gRPC ; 8084 : santé HTTP
EXPOSE 9090 8084
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fs http://localhost:8084/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

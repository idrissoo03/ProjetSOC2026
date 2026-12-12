# Contexte de construction : la racine du dépôt (pour lire contracts/grpc).
#   docker build -f simulateur/Dockerfile -t hopital/simulateur .

# Construction : même arborescence que le dépôt, pour que ../contracts/grpc soit trouvé.
FROM maven:3.9-eclipse-temurin-17 AS construction
WORKDIR /src
COPY simulateur/pom.xml simulateur/pom.xml
RUN mvn -q -B -f simulateur/pom.xml dependency:go-offline
COPY contracts/grpc contracts/grpc
COPY simulateur/src simulateur/src
RUN mvn -q -B -f simulateur/pom.xml package -DskipTests

# Exécution : application en ligne de commande, sans port ni point de santé.
FROM eclipse-temurin:17-jre
RUN useradd --system --no-create-home simulateur
WORKDIR /app
COPY --from=construction /src/simulateur/target/simulateur.jar app.jar
# Remplaçables par un volume sans reconstruire l'image.
COPY simulateur/capteurs.yml capteurs.yml
COPY simulateur/profils profils
USER simulateur
ENV SIMULATEUR_REPERTOIRE=/app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

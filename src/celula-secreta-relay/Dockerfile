# Build a partir da raiz do repositório:
#   docker build -f src/celula-secreta-relay/Dockerfile .

FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY src/pom.xml src/pom.xml
COPY src/celula-secreta-protocol/pom.xml src/celula-secreta-protocol/pom.xml
COPY src/celula-secreta-relay/pom.xml src/celula-secreta-relay/pom.xml
COPY src/CelulaSecretaV2/pom.xml src/CelulaSecretaV2/pom.xml

COPY src/celula-secreta-protocol/src src/celula-secreta-protocol/src
COPY src/celula-secreta-relay/src src/celula-secreta-relay/src

RUN mvn -B -f src/pom.xml -pl celula-secreta-protocol,celula-secreta-relay -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S relay && adduser -S -G relay relay
COPY --from=build /workspace/src/celula-secreta-relay/target/celula-secreta-relay-4.2.0.jar /app/celula-secreta-relay.jar

# RELAY_PORT fica intencionalmente sem valor fixo para respeitar PORT (PaaS) e usar 8080 por padrão.
ENV RELAY_HOST=0.0.0.0 \
    RELAY_HEALTH_PORT=8081

USER relay
EXPOSE 8080 8081

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/celula-secreta-relay.jar"]

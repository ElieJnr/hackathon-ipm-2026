# =====================================================================
# User Service - Groupe 1 - Hackathon Academique IPM 2026
# Construction en deux etapes : l'image finale ne contient que le JRE
# et le jar, pas Maven ni les sources.
# =====================================================================

# ---------- Etape 1 : compilation ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Les dependances sont resolues avant la copie des sources : tant que le
# pom.xml ne change pas, cette couche reste en cache.
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# ---------- Etape 2 : execution ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# L'application ne tourne pas en root.
RUN addgroup -S ipm && adduser -S ipm -G ipm

COPY --from=build /build/target/user-service-1.0.0.jar app.jar
RUN chown ipm:ipm app.jar
USER ipm

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

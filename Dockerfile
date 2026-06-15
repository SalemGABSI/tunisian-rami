# ---- Stage 1: build the Angular SPA ----
FROM node:24-alpine AS frontend
WORKDIR /fe
COPY frontend/package*.json ./
RUN npm install
COPY frontend/ ./
RUN npm run build

# ---- Stage 2: build the Spring Boot JAR with the SPA bundled in ----
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /be
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline || true
COPY backend/ ./
# drop the built SPA into the static resources so the JAR serves it
COPY --from=frontend /fe/dist/frontend/browser/ ./src/main/resources/static/
RUN mvn -q -B -DskipTests package

# ---- Stage 3: small runtime image ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=backend /be/target/*.jar app.jar
# Cloud platforms inject $PORT; Spring reads it (defaults to 8080 locally).
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

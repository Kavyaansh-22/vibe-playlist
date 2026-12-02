# Stage 1: build the React app.
FROM node:22-slim AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --ignore-scripts
COPY frontend ./
RUN npm run build

# Stage 2: build the jar with the full JDK + Maven wrapper, with the React app inside it.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/backend/src/main/resources/static src/main/resources/static
RUN ./mvnw -q package -DskipTests

# Stage 3: run it on a slim JRE-only image (smaller, fewer tools for attackers).
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /app/target/*.jar app.jar
USER app
EXPOSE 8080
# Java takes a quarter of the memory for its heap by default; small hosts need it to use more.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]

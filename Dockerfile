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
RUN useradd --system --uid 1001 app && chown app /app
USER app
# Unpacked, so the class archive below can point at fixed files.
COPY --from=build --chown=app /app/target/*.jar /tmp/app.jar
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination /app && rm /tmp/app.jar

# Small, short-lived machines start Java slowly. Two fixes:
# - the simple C1 compiler and one-thread GC, which start fast and need little memory;
# - a class archive: one practice start here records the loaded classes, and every real start maps them in.
#   The practice start stops before touching the database, so the build needs none.
ENV JAVA_TOOL_OPTIONS="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:MaxRAMPercentage=50"
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
        -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
        -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
        -jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-jar", "app.jar"]

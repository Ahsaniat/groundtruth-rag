# Build stage
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY backend/pom.xml ./pom.xml
RUN mvn -B -q -Dmaven.test.skip=true dependency:go-offline || true
COPY backend/src ./src
RUN mvn -B -q -Dmaven.test.skip=true package

# Runtime stage
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && apt-get clean \
    && mkdir -p /app/reports
COPY --from=build /build/target/groundtruth-0.1.0.jar ./app.jar
COPY corpus ./corpus
USER 1000:1000
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

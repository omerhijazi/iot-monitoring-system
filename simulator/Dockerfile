FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/libs

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /build/target/iotms-simulator-1.0.0.jar app.jar
COPY --from=build /build/target/libs libs
USER app
ENTRYPOINT ["java", "-cp", "app.jar:libs/*", "org.example.iotms.simulator.SimulatorApplication"]
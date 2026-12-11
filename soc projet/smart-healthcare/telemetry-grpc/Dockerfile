FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -B -pl telemetry-grpc -am -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/telemetry-grpc/target/*.jar app.jar
EXPOSE 9090 8085
ENTRYPOINT ["java","-jar","app.jar"]

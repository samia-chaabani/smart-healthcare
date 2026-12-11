FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -B -pl sensor-simulator -am -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/sensor-simulator/target/*.jar app.jar
ENTRYPOINT ["java","-jar","app.jar"]

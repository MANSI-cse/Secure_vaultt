FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY backend-java/pom.xml ./pom.xml
COPY backend-java/src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/target/securevault-backend-1.0.0.jar /app/app.jar
EXPOSE 5000 5001
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

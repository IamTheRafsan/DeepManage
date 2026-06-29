# Step 1: Build phase using Maven and JDK 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY . .
RUN mvn clean package -DskipTests

# Step 2: Lightweight runtime phase using JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Define default environment fallback variables inside the container
ENV SERVER_PORT=8083
ENV SPRING_DATASOURCE_URL=jdbc:mysql://host.docker.internal:3306/deep_manage
ENV SPRING_DATASOURCE_USERNAME=admin
ENV SPRING_DATASOURCE_PASSWORD=1250

EXPOSE ${SERVER_PORT}

ENTRYPOINT ["java", "-jar", "app.jar"]

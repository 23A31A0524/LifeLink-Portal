FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

RUN mkdir -p /root/.m2 && \
    printf '%s\n' \
    '<settings>' \
    '<mirrors>' \
    '<mirror>' \
    '<id>google-maven-central</id>' \
    '<mirrorOf>central</mirrorOf>' \
    '<url>https://maven-central.storage-download.googleapis.com/maven2</url>' \
    '</mirror>' \
    '</mirrors>' \
    '</settings>' > /root/.m2/settings.xml

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

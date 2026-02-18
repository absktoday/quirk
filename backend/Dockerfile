# Payara Micro multi-stage build for Quirk backend
# Stage 1: Build the WAR with Maven
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# Stage 2: Run on Payara Micro
FROM payara/micro:6.2025.2-jdk21
USER root
RUN mkdir -p /opt/payara/deployments /opt/payara/libs
# Download PostgreSQL JDBC driver
ADD https://jdbc.postgresql.org/download/postgresql-42.7.5.jar /opt/payara/libs/postgresql.jar
RUN chmod 644 /opt/payara/libs/postgresql.jar
COPY --from=builder /build/target/backend-1.0-SNAPSHOT.war /opt/payara/deployments/backend.war
COPY post-boot-commands.txt /opt/payara/post-boot-commands.txt
USER payara
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/opt/payara/payara-micro.jar", \
  "--deploy", "/opt/payara/deployments/backend.war", \
  "--addlibs", "/opt/payara/libs", \
  "--postbootcommandfile", "/opt/payara/post-boot-commands.txt", \
  "--nocluster"]

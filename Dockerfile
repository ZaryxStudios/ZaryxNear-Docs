FROM maven:3.9.15-eclipse-temurin-26 AS builder
WORKDIR /app

COPY pom.xml .
COPY app/pom.xml ./app/
COPY autogen/pom.xml ./autogen/
COPY .mvn .mvn
COPY mvnw mvnw
COPY mvnw.cmd mvnw.cmd
COPY app/src ./app/src
COPY autogen/src ./autogen/src

RUN chmod +x ./mvnw

RUN ./mvnw -pl app,autogen -am -DskipTests clean package

# Use distroless for smaller image and smaller attack surface
FROM gcr.io/distroless/java17-debian12:nonroot
WORKDIR /app

COPY --from=builder --chown=nonroot:nonroot app/target/*.jar app.jar

EXPOSE 9093
EXPOSE 8080

# gRPC health probe binary for proper gRPC health checking
COPY --from=builder /usr/local/bin/grpc_health_probe /usr/bin/grpc_health_probe

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD ["/usr/bin/grpc_health_probe", "-addr=:9093"]

ENTRYPOINT ["java", "-jar", "app.jar"]

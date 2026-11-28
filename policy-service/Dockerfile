# Build Stage
FROM eclipse-temurin:25-jdk-noble AS builder
WORKDIR /workspace
RUN apt-get update && apt-get install -y --no-install-recommends maven && rm -rf /var/lib/apt/lists/*
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Runtime Stage
FROM eclipse-temurin:25-jdk-noble
WORKDIR /app
COPY --from=builder /workspace/target/*.jar app.jar
ENV JAVA_OPTS="-Xms64m -Xmx160m -XX:+UseSerialGC"
EXPOSE 8082
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]

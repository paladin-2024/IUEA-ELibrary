FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/usomi-backend.jar app.jar
ENV TZ=Africa/Kampala
# Not root. Mount a volume on /data/uploads to keep uploads.
RUN mkdir -p /data/uploads && chown -R 10001 /data
USER 10001
EXPOSE 5000
# Keep the heap well inside the container's memory limit.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]

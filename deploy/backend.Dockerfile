FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY gradlew build.gradle settings.gradle ./
COPY gradle gradle
RUN ./gradlew dependencies --configuration runtimeClasspath -q >/dev/null
COPY src/main src/main
RUN ./gradlew bootJar -q

FROM eclipse-temurin:21-jre-alpine
RUN adduser -D app
USER app
COPY --from=build /app/build/libs/*.jar /app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=40", "-Duser.timezone=Asia/Seoul", "-jar", "/app.jar"]

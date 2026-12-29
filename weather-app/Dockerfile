FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /build
COPY src/WeatherApp.java src/WeatherApp.java
RUN javac -d out src/WeatherApp.java

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /build/out /app/out
COPY web /app/web
EXPOSE 8080
USER 10001
ENTRYPOINT ["java", "-cp", "/app/out", "WeatherApp"]

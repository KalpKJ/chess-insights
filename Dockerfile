# The image Render runs (#32): built in two stages, so the final image has
# Java's runtime and the app, but not Maven or the source.

# 1. Build the jar.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# The dependencies first, so a change to the code alone reuses this layer.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# 2. Run it, with Stockfish from Ubuntu's package (GPL-3.0; installed, not
# changed or bundled with the app's code: see THIRD_PARTY_NOTICES.md).
FROM eclipse-temurin:21-jre-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends stockfish \
    && rm -rf /var/lib/apt/lists/*
# Not as root: an app that's broken into can do less.
RUN useradd --system --create-home --shell /usr/sbin/nologin app
USER app
WORKDIR /home/app
COPY --from=build /build/target/chess-insights-*.jar app.jar

# Render's free plan has 512 MB. The JVM takes at most 60% of it, leaving
# room for Stockfish and the operating system; the serial collector and
# small thread stacks suit one small CPU.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -Xss512k"
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]

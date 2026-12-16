# Stage 1: Cache Gradle dependencies
FROM gradle:jdk21-noble AS cache
RUN mkdir -p /home/gradle/cache_home
ENV GRADLE_USER_HOME=/home/gradle/cache_home
COPY build.gradle.* /home/gradle/app/
WORKDIR /home/gradle/app
# Only Gradle's caches are wanted here. The visual tests run in CI's Tests job, so their Chromium isn't installed:
# Playwright's own node needs libatomic, which this image doesn't have.
RUN gradle clean build -x visualTest -x installChromium -i --stacktrace

# Stage 2: Build Application
FROM gradle:jdk21-noble AS build
COPY --from=cache /home/gradle/cache_home /home/gradle/.gradle
COPY . /usr/src/app/
WORKDIR /usr/src/app
COPY --chown=gradle:gradle . /home/gradle/src
WORKDIR /home/gradle/src
# Build the fat JAR, Gradle also supports shadow
# and boot JAR by default.
RUN gradle buildFatJar --no-daemon

# Stage 3: Create the Runtime Image
FROM amazoncorretto:25.0.5 AS runtime
EXPOSE 8123:8123
RUN mkdir /app
COPY --from=build /home/gradle/src/build/libs/*.jar /app/partyboi.jar
COPY --from=build /home/gradle/src/build/generated/resources/build-info/build-info.properties /app/build-info.properties
ENTRYPOINT ["java","-jar","/app/partyboi.jar"]

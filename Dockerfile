# Step 1: build the app with the full Java kit
FROM eclipse-temurin:21-jdk AS build
# mvnw checks the fingerprint of Maven's .zip file. Without unzip it would fetch a different file.
RUN apt-get update && apt-get install -y --no-install-recommends unzip
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN ./mvnw -B -ntp -DskipTests package

# Step 2: run it on a smaller image with only what Java needs to run
FROM eclipse-temurin:21-jre
RUN useradd --system lunchmenu && mkdir /data && chown lunchmenu /data
COPY --from=build /build/target/lunch-menu-*.jar /app/lunch-menu.jar
USER lunchmenu

# Inside a container the app must accept outside connections. The "docker run" command
# decides who can really reach it.
ENV SERVER_ADDRESS=0.0.0.0 DATABASE_FILE=/data/menus.db
VOLUME /data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/lunch-menu.jar"]

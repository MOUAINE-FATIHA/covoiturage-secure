# 1 :compilation du WAR exécutable
FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace

# Dépendances d'abord : cette couche n'est refaite que si pom.xml change
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
# Les tests ont besoin d'une base : ils sont lancés par le pipeline, pas pendant la construction de l'image
RUN ./mvnw -B -DskipTests package

#2 : image d'exécution (JRE)
FROM eclipse-temurin:17-jre
WORKDIR /app

# L'application ne tourne pas en root
RUN useradd --system --no-create-home spring
COPY --from=build /workspace/target/covoiturage-*.war app.war
USER spring

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.war"]

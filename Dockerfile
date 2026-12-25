FROM eclipse-temurin:25-jre

EXPOSE 8080

RUN useradd --system support

# Quarkus fast-jar layout: quarkus-run.jar delegates to lib/ and app/.
# The build leaves many files readable by their owner only. They stay owned by root, so
# the server can read its own code but not change it.
COPY --chmod=755 build/quarkus-app/lib/ /app/lib/
COPY --chmod=755 build/quarkus-app/*.jar /app/
COPY --chmod=755 build/quarkus-app/app/ /app/app/
COPY --chmod=755 build/quarkus-app/quarkus/ /app/quarkus/

USER support

# Exec form makes java PID 1, so 'docker stop' SIGTERM reaches Quarkus for a graceful shutdown.
CMD ["java", "-jar", "/app/quarkus-run.jar"]

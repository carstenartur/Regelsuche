# ---------- Standard Web Workbench: Maven production distribution ----------
FROM maven:3.10.0-eclipse-temurin-25-noble AS build
ARG REGELSUCHE_PREPARATION_REVISION
WORKDIR /workspace
COPY . .
RUN mvn --batch-mode --no-transfer-progress -Pfull -pl app -am \
        -Dmaven.test.skip=true package \
    && mkdir -p /workspace/app-distribution \
    && tar -xf app/target/regelsuche-*.tar \
        -C /workspace/app-distribution --strip-components=1 \
    && test -x /workspace/app-distribution/bin/regelsuche \
    && test -s /workspace/app-distribution/regelsuche.jar


# ---------- Default Web Workbench runtime ----------
FROM eclipse-temurin:25.0.5.1_2-jre-noble AS runtime
ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    JAVA_OPTS=""
WORKDIR /opt/regelsuche

# Non-root user for the runtime.
RUN useradd --create-home --uid 10001 regelsuche
COPY --from=build /workspace/app-distribution/ ./
RUN chown -R regelsuche:regelsuche /opt/regelsuche
USER regelsuche

EXPOSE 8080

# Killer-demo default: file-backed local persistence under
# /opt/regelsuche/data so `docker run --rm -p 8080:8080 regelsuche` works
# without any external infrastructure. Override these env vars to switch to
# IN_MEMORY (ephemeral) or REMOTE_NEO4J (Full Mode via docker-compose).
ENV REGELSUCHE_PERSISTENCE_MODE=JSON_FILE \
    REGELSUCHE_PERSISTENCE_PATH=/opt/regelsuche/data
RUN mkdir -p /opt/regelsuche/data
VOLUME ["/opt/regelsuche/data"]

# `serve --host 0.0.0.0` binds the embedded web workbench on all interfaces so
# the container is reachable from the host. Override by passing different
# arguments to `docker run` if you need basic-auth, TLS or a different port.
ENTRYPOINT ["./bin/regelsuche"]
CMD ["serve", "--host", "0.0.0.0", "--port", "8080"]

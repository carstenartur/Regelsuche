# ---------- Legacy Gradle builder: walkthrough target only ----------
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS walkthrough-build
ARG REGELSUCHE_PREPARATION_REVISION
WORKDIR /workspace

# Copy Gradle wrapper and build scripts first to leverage Docker layer caching
# for dependency downloads.
COPY gradlew gradle.properties release.properties settings.gradle build.gradle ./
COPY gradle ./gradle
# app/build.gradle reads the versioned JMH policy during configuration.
COPY config ./config
COPY app/build.gradle ./app/build.gradle
COPY regelsuche-core/build.gradle ./regelsuche-core/build.gradle
COPY regelsuche-egraph/build.gradle ./regelsuche-egraph/build.gradle
COPY regelsuche-search/build.gradle ./regelsuche-search/build.gradle
COPY regelsuche-validation/build.gradle ./regelsuche-validation/build.gradle
COPY regelsuche-solver-ir/build.gradle ./regelsuche-solver-ir/build.gradle
COPY regelsuche-solver-portfolio/build.gradle ./regelsuche-solver-portfolio/build.gradle
COPY regelsuche-measurement-core/build.gradle ./regelsuche-measurement-core/build.gradle
COPY regelsuche-math-algorithms/build.gradle ./regelsuche-math-algorithms/build.gradle
COPY regelsuche-optimization-sdk/build.gradle ./regelsuche-optimization-sdk/build.gradle
COPY regelsuche-math-jas/build.gradle ./regelsuche-math-jas/build.gradle
COPY regelsuche-math-sympy/build.gradle ./regelsuche-math-sympy/build.gradle
COPY regelsuche-persistence/build.gradle ./regelsuche-persistence/build.gradle
COPY regelsuche-persistence-hibernate/build.gradle ./regelsuche-persistence-hibernate/build.gradle
COPY regelsuche-learning/build.gradle ./regelsuche-learning/build.gradle
COPY regelsuche-experiments/build.gradle ./regelsuche-experiments/build.gradle
COPY regelsuche-autopilot/build.gradle ./regelsuche-autopilot/build.gradle
COPY regelsuche-release/build.gradle ./regelsuche-release/build.gradle
COPY regelsuche-cli/build.gradle ./regelsuche-cli/build.gradle
COPY regelsuche-discovery/build.gradle ./regelsuche-discovery/build.gradle
COPY regelsuche-discovery-sdk/build.gradle ./regelsuche-discovery-sdk/build.gradle
COPY regelsuche-plugin-api/build.gradle ./regelsuche-plugin-api/build.gradle
COPY regelsuche-extension-api/build.gradle ./regelsuche-extension-api/build.gradle
COPY regelsuche-extension-runtime/build.gradle ./regelsuche-extension-runtime/build.gradle
COPY regelsuche-bom/build.gradle ./regelsuche-bom/build.gradle
COPY regelsuche-quality/build.gradle ./regelsuche-quality/build.gradle
COPY regelsuche-benchmarks/build.gradle ./regelsuche-benchmarks/build.gradle

# Pre-warm the Gradle distribution and dependency cache.
RUN chmod +x ./gradlew \
    && ./gradlew --no-daemon --version

COPY app ./app
COPY regelsuche-core ./regelsuche-core
COPY regelsuche-egraph ./regelsuche-egraph
COPY regelsuche-search ./regelsuche-search
COPY regelsuche-validation ./regelsuche-validation
COPY regelsuche-solver-ir ./regelsuche-solver-ir
COPY regelsuche-solver-portfolio ./regelsuche-solver-portfolio
COPY regelsuche-measurement-core ./regelsuche-measurement-core
COPY regelsuche-math-algorithms ./regelsuche-math-algorithms
COPY regelsuche-optimization-sdk ./regelsuche-optimization-sdk
COPY regelsuche-math-jas ./regelsuche-math-jas
COPY regelsuche-math-sympy ./regelsuche-math-sympy
COPY regelsuche-persistence ./regelsuche-persistence
COPY regelsuche-persistence-hibernate ./regelsuche-persistence-hibernate
COPY regelsuche-learning ./regelsuche-learning
COPY regelsuche-experiments ./regelsuche-experiments
COPY regelsuche-autopilot ./regelsuche-autopilot
COPY regelsuche-release ./regelsuche-release
COPY regelsuche-cli ./regelsuche-cli
COPY regelsuche-discovery ./regelsuche-discovery
COPY regelsuche-discovery-sdk ./regelsuche-discovery-sdk
COPY regelsuche-plugin-api ./regelsuche-plugin-api
COPY regelsuche-extension-api ./regelsuche-extension-api
COPY regelsuche-extension-runtime ./regelsuche-extension-runtime
COPY regelsuche-bom ./regelsuche-bom
COPY regelsuche-quality ./regelsuche-quality
COPY regelsuche-benchmarks ./regelsuche-benchmarks

# Gradle verification tasks declared by the module build scripts reference
# repository-owned verifiers and public schemas during project configuration.
# Keep those inputs inside the isolated Docker build context as well, even
# though installDist does not execute the verification lifecycle itself.
COPY scripts ./scripts
COPY docs ./docs

# Build the runnable distribution.
RUN ./gradlew --no-daemon :app:installDist -x test


# ---------- Optional qualified autonomous-discovery walkthrough ----------
# Build explicitly with `docker build --target walkthrough ...`. This stage is
# deliberately not last: an ordinary `docker build .` must produce the normal
# Web Workbench runtime image documented by the README and Dockerfile comments.
FROM walkthrough-build AS walkthrough
ARG REGELSUCHE_REPOSITORY_REVISION
ENV REGELSUCHE_REPOSITORY_REVISION=${REGELSUCHE_REPOSITORY_REVISION}
RUN mkdir -p /out
VOLUME ["/out"]
ENTRYPOINT ["./gradlew", "--no-daemon", ":regelsuche-release:runAutonomousDiscoveryWalkthrough", "-PwalkthroughOutput=/out"]


# ---------- Standard Web Workbench: Maven production distribution ----------
# Keep the legacy Gradle walkthrough target above independently reproducible.
# The default runtime below depends only on this Maven build stage.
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

FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY . .
RUN --mount=type=secret,id=build_ca_cert,target=/tmp/build-ca.crt,required=false \
    set -eu; \
    if [ -s /tmp/build-ca.crt ]; then \
      install -m 0644 /tmp/build-ca.crt /usr/local/share/ca-certificates/workflowx-build-ca.crt; \
      update-ca-certificates; \
      keytool -importcert -noprompt -trustcacerts \
        -alias workflowx-build-ca \
        -file /tmp/build-ca.crt \
        -keystore "$JAVA_HOME/lib/security/cacerts" \
        -storepass changeit; \
    fi; \
    ./mvnw -B -DskipTests package; \
    cp target/workflowx-*.jar /workspace/app.jar

FROM eclipse-temurin:17-jre-jammy

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 workflowx \
    && useradd --system --uid 10001 --gid workflowx --home-dir /app workflowx

WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/app.jar /app/app.jar

USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD curl --fail --silent http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]

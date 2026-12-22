# The jar is architecture-independent, so build it once on the native platform.
FROM --platform=$BUILDPLATFORM maven:3-eclipse-temurin-27 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn --batch-mode --no-transfer-progress dependency:go-offline
COPY src src
RUN mvn --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:27-jre
ARG TARGETARCH
ARG SPEEDTEST_VERSION=1.3.0
ARG SPEEDTEST_SHA256_AMD64=e0ab79b62393c1d8950ac35cbf49385544b7bc515b6d2c354475dbccca055a7d
ARG SPEEDTEST_SHA256_ARM64=ef97c6f3c3717744e71ea986452599251c2f66105b84186fe7a364ebcb2279a6
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
RUN case "$TARGETARCH" in \
        amd64) arch=x86_64; sha256=$SPEEDTEST_SHA256_AMD64 ;; \
        arm64) arch=aarch64; sha256=$SPEEDTEST_SHA256_ARM64 ;; \
        *) echo "unsupported architecture: $TARGETARCH" >&2; exit 1 ;; \
    esac \
    && curl -fsSL -o /tmp/speedtest.tgz \
        "https://install.speedtest.net/app/cli/ookla-speedtest-${SPEEDTEST_VERSION}-linux-${arch}.tgz" \
    && echo "$sha256  /tmp/speedtest.tgz" | sha256sum -c - \
    && tar -xz -C /usr/local/bin -f /tmp/speedtest.tgz speedtest \
    && rm /tmp/speedtest.tgz \
    && useradd --system --create-home speedtest
USER speedtest
COPY --from=build /src/target/speedtest-exporter.jar /app/speedtest-exporter.jar
EXPOSE 9798
ENTRYPOINT ["java", "-jar", "/app/speedtest-exporter.jar"]

FROM eclipse-temurin:21-jre

USER root

RUN apt-get update \
    && apt-get install -y --no-install-recommends --only-upgrade \
        libc-bin libc-gconv-modules-extra libc6 locales login.defs passwd \
    && rm -rf /var/lib/apt/lists/* \
    && rm -f /usr/bin/pebble

WORKDIR /app
COPY target/shipping-service-*.jar app.jar
USER 10001
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "app.jar"]

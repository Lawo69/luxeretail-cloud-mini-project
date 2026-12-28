FROM eclipse-temurin:21-jre

USER root

RUN apt-get update \
    && apt-get install -y --no-install-recommends --only-upgrade \
        libc-bin \
        libc-gconv-modules-extra \
        libc6 \
        locales \
        login.defs \
        passwd \
    && rm -rf /var/lib/apt/lists/*

# Remove unused vulnerable service manager
RUN rm -f /usr/bin/pebble

WORKDIR /app

COPY target/*-aws.jar app.jar

USER 10001
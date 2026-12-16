FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2404:v1.2.0

LABEL maintainer="Orbit Core Team"

ENV HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090
ENV HTTPS_PROXY=http://proxy.ess.gslb.entsec.com:9090

COPY ./settings.xml /home/orbit/.m2/settings.xml

RUN chown -R orbit:orbit /home/orbit/.m2 && \
    apt update && \
    apt install -y maven openjdk-17-jdk

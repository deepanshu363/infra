# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:18.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN apt-get install -y \
    g++ \
    openjdk-8-jdk \
    p7zip-full \
    php-curl \
    python3-venv \
    xz-utils

INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python.sh

# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM --platform=linux/arm64 artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:22.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN apt-get install -y \
    binutils \
    g++ \
    golang-go \
    java-common \
    npm \
    openjdk-8-jdk \
    openssh-server \
    p7zip-full \
    php-curl \
    python3-venv \
    virtualenv \
    xz-utils

INCLUDE+ config/ubuntu/Dockerfile.ssh
INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python.sh

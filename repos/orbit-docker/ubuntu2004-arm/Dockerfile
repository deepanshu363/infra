# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

# Base
#######
FROM --platform=linux/arm64 artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:20.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN apt update
RUN apt-get install -y \
    binutils \
    g++ \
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

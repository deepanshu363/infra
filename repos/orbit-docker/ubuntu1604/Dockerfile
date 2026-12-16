# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:16.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN apt-get install -y \
    checkinstall \
    g++ \
    openjdk-8-jdk \
    p7zip-full \
    php-curl \
    python3-venv \
    tk-dev \
    xz-utils

INCLUDE+ config/Dockerfile.masign
INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python-ssl.sh

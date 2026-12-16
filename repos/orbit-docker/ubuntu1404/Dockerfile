# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:14.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN add-apt-repository ppa:openjdk-r/ppa && \
    apt-get update && \
    apt-get install -y \
        checkinstall \
        g++ \
        openjdk-8-jdk \
        p7zip-full \
        php5-curl \
        tar \
        tk-dev \
        xz-utils

INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python-ssl.sh

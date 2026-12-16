# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/i386/ubuntu:14.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN add-apt-repository ppa:openjdk-r/ppa && \
    apt-get update -y && \
    apt-get install -y \
        binutils \
        checkinstall \
        curl \
        g++ \
        java-common \
        libstdc++5 \
        openjdk-8-jdk \
        openssh-server \
        p7zip-full \
        php5-curl \
        python-dev \
        python-pip \
        python-software-properties \
        python-virtualenv \
        rpm \
        tar \
        tk-dev \
        xz-utils

INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python-ssl.sh

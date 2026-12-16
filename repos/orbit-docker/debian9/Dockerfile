# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/debian:9

INCLUDE+ config/Dockerfile
INCLUDE+ config/debian/Dockerfile.before

RUN apt-get install -y \
    libcurl4-gnutls-dev \
    openjdk-8-jdk  
INCLUDE+ config/debian/Dockerfile.after

RUN /tmp/install-python-ssl.sh

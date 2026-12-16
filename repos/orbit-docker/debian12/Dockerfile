# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/debian:12

INCLUDE+ config/Dockerfile
INCLUDE+ config/debian/Dockerfile.before

RUN apt-get install -y default-jdk default-jre

INCLUDE+ config/Dockerfile.masign
INCLUDE+ config/debian/Dockerfile.after

RUN /tmp/install-python.sh

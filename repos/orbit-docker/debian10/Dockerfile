# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/debian:10

INCLUDE+ config/Dockerfile
INCLUDE+ config/debian/Dockerfile.before

RUN apt-get install -y \
    default-jdk \
    default-jre \
    gnupg \
    libcurl4-gnutls-dev \
    openjdk-11-jdk \
    openssh-server

RUN sed -i 's|session    required     pam_loginuid.so|session    optional     pam_loginuid.so|g' /etc/pam.d/sshd && \
    mkdir -p /var/run/sshd

INCLUDE+ config/Dockerfile.masign
INCLUDE+ config/debian/Dockerfile.after

RUN /tmp/install-python.sh

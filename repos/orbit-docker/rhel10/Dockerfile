FROM registry.access.redhat.com/ubi10-beta/ubi:10.0-beta-1741674993

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal


ENV UID 1000
ENV GID 1000

# GIT Setup
ENV GIT_USERNAME "Orbit Core Team"
ENV GIT_EMAIL "_310343@trellix.com"

RUN dnf -y update

# Clean repos and update packages
RUN dnf install --allowerasing -y \
    bash \
    cifs-utils \
    cmake \
    curl \
    gcc \
    gcc-c++ \
    git \
    iputils \
    java-devel \
    make \
    openssh-server \
    procps \
    python3 \
    python3-pip \
    rsync \
    samba-client \
    sudo \
    tar \
    unzip \
    wget \
    which \
    xz \
    zip \
    git-lfs

# Add orbit user
RUN mkdir -p /home/orbit && \
    groupadd -r orbit -g $GID && \
    useradd -u $UID -r -g orbit -d /home/orbit -s /bin/bash -c "orbit user" orbit

# Add profile .ssh directory and authorized keys
RUN mkdir /home/orbit/.ssh
ADD ./config /home/orbit
COPY ./config/authorized_keys /home/orbit/.ssh/authorized_keys
COPY ./config/.bash_profile /home/orbit/.bash_profile
RUN chown -R orbit:orbit /home/orbit

RUN echo "export PATH=/usr/local/git/bin:$PATH" >> /etc/bashrc
RUN echo "export PATH=/usr/local/bin/groovy/bin:$PATH" >> /etc/bashrc

#Installing ANT and Maven
COPY config/install-apache.sh /tmp
RUN chmod +x /tmp/install-apache.sh && /tmp/install-apache.sh

# Download and install Bullseye
COPY config/install-bullseye.sh .
RUN chmod +x install-bullseye.sh && ./install-bullseye.sh


#Create a link for the custom orbit Python 3 location
RUN mkdir -p /usr/local/orbit/python/bin/ && ln -s $(which python3) /usr/local/orbit/python/bin/python

RUN /usr/bin/ssh-keygen -A

# Set SSH Configuration to allow remote logins without /proc write access
RUN sed -ri 's/^session\s+required\s+pam_loginuid.so$/session optional pam_loginuid.so/' /etc/pam.d/sshd

# Add the jenkins user to sudoers
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> etc/sudoers


RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit


# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

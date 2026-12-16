# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

# Base
#######
FROM --platform=linux/amd64 artifactory.trellix.com/orbit-docker-local/base/amazonlinux:latest

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal \
    UID=1000 \
    GID=1000 \
    GIT_USERNAME="Orbit Core Team" \
    GIT_EMAIL="_310343@trellix.com" \
    JAVA_HOME="/usr/java/jdk1.8.0_131"

# Clean repos and update packages
RUN yum clean all \
    && yum makecache \
    && yum -y update \
    && yum install -y \
    openssh-server \
    sudo \
    bash \
    which \
    cifs-utils \
    iputils \
    wget \
    curl \
    zip \
    unzip \
    tar \
    make \
    gcc \
    xz \
    samba-client \
    git \
    cmake \
    gcc-c++ \
    python3 \
    python3-pip \
    zlib-devel \
    bzip2-devel \
    libffi-devel \
    openssl11-devel \
    yum-utils.noarch \
    rsync \
    p7zip \
    https://dl.fedoraproject.org/pub/epel/epel-release-latest-7.noarch.rpm

# Add orbit user
# Add profile .ssh directory and authorized keys
INCLUDE+ config/amazon_linux/Dockerfile.before

RUN mv /var/lib/rpm /opt/ \
	&& rpm --rebuilddb \
    && rm -rf /var/lib/rpm \
	&& mv /opt/rpm /var/lib \
	&& rpm --rebuilddb

# Installing git-lfs
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/gitlfs/2.4.0.3/git-lfs-2.4.0-3.el7.x86_64.rpm \
    && rpm --rebuilddb; yum localinstall -y /git-lfs-2.4.0-3.el7.x86_64.rpm \
    && rm /git-lfs-2.4.0-3.el7.x86_64.rpm


# Download and extract Maven package to /usr/local
# Download and install Apache Ant 1.9.4
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/3.3.9/apache-maven-3.3.9-bin.tar.gz \
    && tar -C /usr/local -zxvf apache-maven-3.3.9-bin.tar.gz \
    && ln -s /usr/local/apache-maven-3.3.9/bin/mvn /usr/bin/mvn \
    && rm apache-maven-3.3.9-bin.tar.gz \
    && mkdir -p /opt/apps/ant \
    && chown -R orbit:orbit /opt/apps/ant \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/1.9.4/apache-ant-1.9.4-bin.tar.gz \
    && su - orbit -c 'tar -C /opt/apps/ant -zxvf /apache-ant-1.9.4-bin.tar.gz' \
    && su - orbit -c 'cd /opt/apps/ant && ln -s apache-ant-1.9.4 current' \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm apache-ant-1.9.4-bin.tar.gz

# Install python3
ENV CFLAGS="-I/usr/include/openssl11"
ENV LDFLAGS="-L/usr/lib64/openssl11" 
# Download and install openJDK, python
COPY config/*.sh /tmp
RUN chmod +x /tmp/*.sh \
    && /tmp/install-openJDK.sh \
    && /tmp/install-python.sh

INCLUDE+ config/amazon_linux/Dockerfile.after

# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

# Base
#######
FROM --platform=linux/arm64 artifactory.trellix.com/orbit-dockerhub-remote/amazonlinux:2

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
    JAVA_HOME="/usr/java/jdk-11.0.23+9"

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
    git-lfs \
    https://dl.fedoraproject.org/pub/epel/epel-release-latest-7.noarch.rpm

#Installing P7zip (https://gist.github.com/mahantheshhv/30b2dc41fd731df245e1)  
RUN yum-config-manager --enable epel
RUN yum install -y p7zip

# Add orbit user
# Add profile .ssh directory and authorized keys
INCLUDE+ config/amazon_linux/Dockerfile.before

RUN mv /var/lib/rpm /opt/ \
    && rpm --rebuilddb
RUN rm -rf /var/lib/rpm \
    && mv /opt/rpm /var/lib \
    && rpm --rebuilddb

# Install JDK v11.0.23
RUN wget --no-check-certificate https://aka.ms/download-jdk/microsoft-jdk-11.0.23-linux-aarch64.tar.gz -O microsoft-jdk-11.0.23-linux-aarch64.tar.gz \
    && mkdir -p /usr/java \
    && tar -C /usr/java -zxvf microsoft-jdk-11.0.23-linux-aarch64.tar.gz \
    && ln -s /usr/java/jdk-11.0.23+9/bin/java /usr/bin/java \
    && chown -R root:root /usr/java \
    && rm -rf microsoft-jdk-11.0.23-linux-aarch64.tar.gz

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
COPY config/install-python.sh .
RUN chmod +x install-python.sh && ./install-python.sh

INCLUDE+ config/amazon_linux/Dockerfile.after

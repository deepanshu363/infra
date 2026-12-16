FROM artifactory.trellix.com/orbit-docker-local/base/rocky_linux:latest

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

COPY config/install-python.sh /tmp
COPY config/install-python-ssl.sh /tmp

RUN yum -y update 

# Clean repos and update packages
RUN yum install --allowerasing -y \
    openssh-server \
    sudo \
    bash \
    which \
    cifs-utils \
    iputils \
    rsync \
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
    java-devel \
    python3 \
    python3-pip
	
#Installing p7zip

RUN dnf install -y epel-release

RUN dnf install -y \
    p7zip \
    p7zip-plugins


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

RUN yum clean all \
    && yum makecache

RUN mv /var/lib/rpm /opt/ \
	&& rpm --rebuilddb
RUN rm -rf /var/lib/rpm \
	&& mv /opt/rpm /var/lib \
	&& rpm --rebuilddb

# Install Python 3.9 dependencies
RUN yum install -y \
        curl-devel \
        expat-devel \
        gettext-devel \
        openssl-devel \
        bzip2-devel \
        zlib-devel \
        libffi-devel \
        gcc perl-ExtUtils-MakeMaker

#Installing git-lfs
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

RUN /usr/bin/ssh-keygen -A

# Set SSH Configuration to allow remote logins without /proc write access
RUN sed -ri 's/^session\s+required\s+pam_loginuid.so$/session optional pam_loginuid.so/' /etc/pam.d/sshd

# Add the jenkins user to sudoers
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> etc/sudoers

# Install python 3.9.18
RUN chmod +x /tmp/install-python-ssl.sh /tmp/install-python.sh && /tmp/install-python-ssl.sh

RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit


# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]
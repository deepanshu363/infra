FROM artifactory.trellix.com/orbit-docker-local/base/ensl_orbitteam/oel7.9:latest

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

# User ID
ENV UID 1000
ENV GID 1000

# GIT Setup
ENV GIT_USERNAME "Orbit Core Team"
ENV GIT_EMAIL "_310343@trellix.com"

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

COPY config/install-python.sh /tmp
COPY config/install-python-ssl.sh /tmp

# Add required packages
RUN yum update -y \
    && yum -y install \
        cifs-utils \
        cmake \
        gcc-c++ \
        keyutils \
        make \
        openssh-server \
        p7zip \
        rsync \
        sudo \
        unzip \
        wget \
        which

# Add orbit to sudoers list
RUN echo "orbit        ALL=(ALL)       NOPASSWD: ALL" >> /etc/sudoers

#Install git 2.21
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/git/2.21.0/git-2.21.0.tar.gz \
    && tar -C /tmp/ -zxvf /git-2.21.0.tar.gz \
    && yum install -y \
        curl-devel \
        expat-devel \
        gettext-devel \
        openssl-devel \
        zlib-devel \
        bzip2-devel \
        libffi-devel \
        gcc perl-ExtUtils-MakeMaker \
        tar \
        xz \
&& cd /tmp/git-2.21.0 && make prefix=/usr/local/git all && make prefix=/usr/local/git install


# Download and install Bullseye
COPY config/install-bullseye.sh .
RUN chmod +x install-bullseye.sh && ./install-bullseye.sh

RUN echo "export PATH=/usr/local/git/bin:$PATH" >> /etc/bashrc \
    && rm -rf /tmp/git-2.21.0.tar.gz \
    && rm -rf /tmp/git-2.21.0
ENV PATH "/usr/local/git/bin:$PATH"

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

# Download and install openJDK
COPY config/install-openJDK.sh .
RUN chmod +x install-openJDK.sh && ./install-openJDK.sh
RUN echo "export PATH=/usr/local/git/bin:$PATH" >> ~/.bash_profile
RUN source ~/.bash_profile

#Install python3
RUN chmod +x /tmp/install-python-ssl.sh /tmp/install-python.sh && /tmp/install-python-ssl.sh


RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit


# Standard SSH port
EXPOSE 22

#Remove parent image entrypoint
ENTRYPOINT []

# Default command
CMD ["/usr/sbin/sshd", "-D"]

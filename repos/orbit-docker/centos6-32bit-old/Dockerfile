FROM artifactory.trellix.com/orbit-docker-local/base/centos6.32bit:latest
MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV UID 1000
ENV GID 1000

ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

RUN mkdir -p /home/orbit && \
    groupadd -r orbit -g $GID && \
    useradd -u $UID -r -g orbit -d /home/orbit -s /bin/bash -c "orbit user" orbit

# Add profile .ssh directory and authorized keys
ADD ./config /home/orbit
COPY ./config/authorized_keys /home/orbit/.ssh/authorized_keys
COPY ./config/.bash_profile /home/orbit/.bash_profile

# Paramaters: --build-arg gitBranch=master --build-arg gitUser=svcacct-filemaster ...
#ARG gitBranch
#ARG gitUser
#ARG gitPass

# Add required packages
RUN rm -rf /etc/yum.repos.d/rm CentOS-*
RUN rm -rf /var/cache/yum/i386/6/
RUN curl https://www.getpagespeed.com/files/centos6-eol.repo --output /etc/yum.repos.d/CentOS-Base.repo

RUN yum clean all
RUN yum -y update && yum clean all
RUN yum -y install \
        p7zip \
        sudo \
        cmake \
        make \
        gcc \
        gcc-c++ \
        glibc.i686 \
        wget \
        git \
        openssl-devel \
        zlib-devel \
        openssh-server \
        openssh-clients \
        compat-libstdc++-33
        
#Installing the uvscan
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/VSCL/615/vscl-l32-615-l.tar.gz \
    && mkdir -p /opt/apps/uvscan && tar -xvf /vscl-l32-615-l.tar.gz -C /opt/apps/uvscan/ \
    && rm /vscl-l32-615-l.tar.gz


RUN wget http://springdale.princeton.edu/data/springdale/6/i386/os/Computational/git-lfs-1.1.0-1.sdl6.i686.rpm \
    && rpm -Uvh git-lfs-1.1.0-1.sdl6.i686.rpm

RUN echo "export PATH=/usr/local/git/bin:$PATH" >> /etc/bashrc \
    && rm -rf /tmp/git-2.21.0.tar.gz \
    && rm -rf /tmp/git-2.21.0
    
RUN ssh-keygen -P "" -t dsa -f /etc/ssh/ssh_host_dsa_key
RUN ssh-keygen -P "" -t rsa -f /etc/ssh/ssh_host_rsa_key
# Add MAC al with MACs hmac-sha1 to make slave connection works
RUN sed -i -e "s/MACs /MACs hmac-sha1,/g" /etc/ssh/sshd_config
# Download and extract Maven package to /usr/local
# Download and install Apache Ant 1.9.4
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/3.3.9/apache-maven-3.3.9-bin.tar.gz \
    && tar -C /usr/local -zxvf apache-maven-3.3.9-bin.tar.gz \
    && ln -s /usr/local/apache-maven-3.3.9/bin/mvn /usr/bin/mvn \
    && rm apache-maven-3.3.9-bin.tar.gz \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/1.9.4/apache-ant-1.9.4-bin.tar.gz \
    && mkdir -p /opt/apps/ant \
    && chown -R orbit:orbit /opt/apps/ant \
    && su - orbit -c 'tar -C /opt/apps/ant -zxvf /apache-ant-1.9.4-bin.tar.gz' \
    && su - orbit -c 'cd /opt/apps/ant && ln -s apache-ant-1.9.4 current' \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm apache-ant-1.9.4-bin.tar.gz

RUN  yum install -y unzip \
        java \
       openjdk-7-jdk \
       openjdk-8-jdk \
       openjdk-8-jre \
       xz
ENV JAVA_HOME /etc/alternatives/jre_openjdk

#Install python3
COPY config/install-python.sh .
RUN chmod +x install-python.sh && ./install-python.sh

RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit

RUN mkdir -p /opt/apps/masign/ \
    && chown -R orbit:orbit /opt/apps/masign/ \
    && su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url \"https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/tools/masign/genlnx/64/masign\" --output /opt/apps/masign/masign" \
    && su - orbit -c 'chmod +x /opt/apps/masign/masign'

# Enable baseurl in yum repo config files to avoid Web Gateway blocking mirror urls
RUN sed 's/^#baseurl/baseurl/;s/^mirrorlist/#&/' /etc/yum.repos.d/CentOS-Vault.repo > /etc/yum.repos.d/CentOS-Vault.repo.1 \
        && mv -f /etc/yum.repos.d/CentOS-Vault.repo.1 /etc/yum.repos.d/CentOS-Vault.repo
RUN sed 's/^#baseurl/baseurl/;s/^mirrorlist/#&/' /etc/yum.repos.d/CentOS-Media.repo > /etc/yum.repos.d/CentOS-Media.repo.1 \
        && mv -f /etc/yum.repos.d/CentOS-Media.repo.1 /etc/yum.repos.d/CentOS-Media.repo
RUN sed 's/^#baseurl/baseurl/;s/^mirrorlist/#&/' /etc/yum.repos.d/CentOS-fasttrack.repo > /etc/yum.repos.d/CentOS-fasttrack.repo.1 \
        && mv -f /etc/yum.repos.d/CentOS-fasttrack.repo.1 /etc/yum.repos.d/CentOS-fasttrack.repo
RUN sed 's/^#baseurl/baseurl/;s/^mirrorlist/#&/' /etc/yum.repos.d/CentOS-Debuginfo.repo > /etc/yum.repos.d/CentOS-Debuginfo.repo.1 \
        && mv -f /etc/yum.repos.d/CentOS-Debuginfo.repo.1 /etc/yum.repos.d/CentOS-Debuginfo.repo
RUN sed 's/^#baseurl/baseurl/;s/^mirrorlist/#&/' /etc/yum.repos.d/CentOS-Base.repo > /etc/yum.repos.d/CentOS-Base.repo.1 \
        && mv -f /etc/yum.repos.d/CentOS-Base.repo.1 /etc/yum.repos.d/CentOS-Base.repo

# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

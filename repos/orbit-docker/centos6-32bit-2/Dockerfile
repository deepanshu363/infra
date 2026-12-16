FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/centos6-32bit:v1.0.0
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090

ENV HTTP_PROXY=$proxy \
    HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal


#Replace yum repo files as centos6 has been EOL
RUN  rm /etc/yum.repos.d/*
COPY repos/* /etc/yum.repos.d/

RUN yum clean all && yum makecache \
    && rpm --rebuilddb && yum -y update && yum groupinstall -y "development tools"
RUN yum -y install \
        sudo \
        cmake \
        make \
        gcc \
        gcc-c++ \
        glibc.i686 \
        compat-libstdc++-33 \
        cifs-utils \
        keyutils \
        rsync \ 
        openssl-devel \
        openssh-server \
        openssh-clients \ 
        curl-devel \
        expat-devel \
        gettext-devel \
        bzip2-devel \
        zlib-devel \
        libffi-devel \
        perl-ExtUtils-MakeMaker ncurses-devel sqlite-devel readline-devel tk-devel gdbm-devel db4-devel libpcap-devel xz-devel 

COPY config/install-python.sh config/install-python-ssl.sh /tmp/

#Install python3
RUN chmod +x /tmp/install-python-ssl.sh /tmp/install-python.sh && /tmp/install-python-ssl.sh linux-x86
# Add the jenkins user to sudoers
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> etc/sudoers

# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

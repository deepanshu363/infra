FROM artifactory.trellix.com/orbit-docker-local/orbit-base/centos73:latest

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

COPY config/*.sh /tmp/

# Adding an Increased timeout because of Corporate Proxy issues
RUN echo 'timeout=300' >> /etc/yum.conf 

# Add required packages
RUN yum clean all \
    && yum makecache \
    && rpm --rebuilddb \
    && yum update -y \
    && yum -y install \
        p7zip \
        cmake \
        gcc-c++ \
        rsync  \
        glibc-devel.i686 \
        python3

#Install git 2.21
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/git/2.21.0/git-2.21.0.tar.gz \
    && tar -C /tmp/ -zxvf /git-2.21.0.tar.gz \
    && yum install -y \
        curl-devel \
        expat-devel \
        gettext-devel \
        openssl-devel \
        bzip2-devel \
        zlib-devel \
        libffi-devel \
        gcc perl-ExtUtils-MakeMaker \
&& cd /tmp/git-2.21.0 && make prefix=/usr/local/git all && make prefix=/usr/local/git install
RUN yum remove -y \
    curl-devel \
    expat-devel \
    gettext-devel \
    perl-ExtUtils-MakeMaker
RUN echo "export PATH=/usr/local/git/bin:$PATH" >> /etc/bashrc \
    && rm -rf /tmp/git-2.21.0.tar.gz \
    && rm -rf /tmp/git-2.21.0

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


RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Groovy/2.5.6/apache-groovy-binary-2.5.6.zip \
    && unzip apache-groovy-binary-2.5.6.zip -d /usr/local/bin/ \
    && ln -s /usr/local/bin/groovy-2.5.6/bin/groovy /usr/local/bin/groovy \
    && groovy -v \
    && rm apache-groovy-binary-2.5.6.zip
RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit

# Download and install openJDK
RUN chmod +x /tmp/*.sh \
    && /tmp/install-openJDK.sh \
    && /tmp/install-python-ssl.sh

# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

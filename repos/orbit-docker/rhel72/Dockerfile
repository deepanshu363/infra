FROM artifactory.trellix.com/orbit-docker-local/rhel-base/rhel7:7.2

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
COPY ./config/redhat.repo /etc/yum.repos.d/redhat.repo
RUN chown -R orbit:orbit /home/orbit

# Clean repos and update packages
RUN yum install -y \
    cifs-utils \
    curl \
    gcc \
    git \
    iputils \
    make \
    openssh-server \
    p7zip \
    rsync \
    samba-client \
    sudo \
    tar \
    unzip \
    wget \
    which \
    xz \
    yum-plugin-ovl \
    zip

# Download and install Bullseye
COPY config/install-bullseye.sh .
RUN chmod +x install-bullseye.sh && ./install-bullseye.sh

# Download Perl Modules required for Coverity result upload
RUN yum clean all
RUN rpm --rebuilddb \
    && yum install -y \
       "perl" \
       "cpan" \
       "perl(ExtUtils::Manifest)" \
       "perl(Test::Harness)" \
       "perl(JSON)" \
       "perl(XML::Simple)" 

# Configure CPAN and download
ENV FTP_PROXY=ftp://proxy.ess.gslb.entsec.com:9090
ENV ftp_proxy=$FTP_PROXY 

COPY ./config/MyConfig.pm /root/.cpan/CPAN/MyConfig.pm
RUN cpan -fi Canary::Stability JSON::XS SOAP::Lite
	   
# gen dummy keys, centos doesn't autogen them like ubuntu does
RUN /usr/bin/ssh-keygen -A

# Set SSH Configuration to allow remote logins without /proc write access
RUN sed -ri 's/^session\s+required\s+pam_loginuid.so$/session optional pam_loginuid.so/' /etc/pam.d/sshd

# Add the jenkins user to sudoers
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> etc/sudoers

#Remove old version of openssh-server, which is breaking SSH connection
RUN yum remove -y openssh-server

#Install epel repo to install 7za
RUN rpm -ivh https://dl.fedoraproject.org/pub/epel/epel-release-latest-7.noarch.rpm

# Add required packages
RUN yum -y install \
        cmake \
        gcc-c++ \
        openssh-server \
        python3

#Install git 2.21
RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/git/2.21.0/git-2.21.0.tar.gz \
    && tar -C /tmp/ -zxvf /git-2.21.0.tar.gz --no-same-owner \
    && yum install -y \
        curl-devel \
        expat-devel \
        gettext-devel \
        openssl-devel \
        bzip2-devel \
        zlib-devel \
        gcc perl-ExtUtils-MakeMaker \
&& cd /tmp/git-2.21.0 && make prefix=/usr/local/git all && make prefix=/usr/local/git install 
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

# Download and install openJDK
COPY config/install-openJDK.sh .
RUN chmod +x install-openJDK.sh && ./install-openJDK.sh

RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Groovy/2.5.6/apache-groovy-binary-2.5.6.zip \
    && unzip apache-groovy-binary-2.5.6.zip -d /usr/local/bin/ \
    && ln -s /usr/local/bin/groovy-2.5.6/bin/groovy /usr/local/bin/groovy \
    && groovy -v \
    && rm apache-groovy-binary-2.5.6.zip
RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit
RUN rm -f /run/nologin

#Install Python 3.9.18
COPY config/install-python.sh /tmp
COPY config/install-python-ssl.sh /tmp
RUN chmod +x /tmp/install-python.sh && chmod +x /tmp/install-python-ssl.sh && ./tmp/install-python-ssl.sh

# Standard SSH port
EXPOSE 22

#Remove parent image entrypoint
ENTRYPOINT []

# Default command
CMD ["/usr/sbin/sshd", "-D"]
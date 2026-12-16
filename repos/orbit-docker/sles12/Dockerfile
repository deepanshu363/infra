FROM artifactory.trellix.com/orbit-docker-local/orbit-base/sles12sp4:latest
MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

# GIT Setup
#
ENV GIT_USERNAME "Orbit Core Team"
ENV GIT_EMAIL "_310343@trellix.com"

# Add orbit user
ENV UID 1000
ENV GID 1000
RUN mkdir -p /home/orbit && \
     groupadd -r orbit -g $GID && \
        useradd -u $UID -r -g orbit -d /home/orbit -s /bin/bash -c "orbit user" orbit
# Add profile .ssh directory and authorized keys
RUN mkdir /home/orbit/.ssh
ADD ./config /home/orbit
COPY ./config/authorized_keys /home/orbit/.ssh/authorized_keys
COPY ./config/.bash_profile /home/orbit/.bash_profile
RUN chmod 600 /home/orbit/.ssh/authorized_keys \
    && chown orbit:orbit -R /home/orbit
RUN update-ca-certificates \
        && zypper ref -s \
        && zypper -n in vim \
        && zypper repos -E \
        && zypper install -y \
                curl \
                wget \
                unzip \
                git \
                p7zip \
                sudo \
                file-devel \
                gcc \
                java
RUN mkdir -p /opt/apps/masign/ \
    && chown -R orbit:orbit /opt/apps/masign/ \
    && su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url \"https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/tools/masign/genlnx/64/masign\" --output /opt/apps/masign/masign" \
    && su - orbit -c 'chmod +x /opt/apps/masign/masign'
RUN zypper install -y \
        gcc-c++ \
        glibc-32bit \
        libelf-devel \
        libuuid-devel \
        ncurses-devel \
        pam-devel \
        rpm-build \
        bison \
        flex
RUN zypper install -y open-vm-tools
#RUN zypper install -y installBuilder
RUN curl -s https://packagecloud.io/install/repositories/github/git-lfs/script.rpm.sh | env os=opensuse dist=42.3 bash \
        && zypper install -y git-lfs
# Set SSH Configuration to allow remote logins without /proc write access
RUN ssh-keygen -q -N "" -t dsa -f /etc/ssh/ssh_host_dsa_key
RUN ssh-keygen -q -N "" -t rsa -f /etc/ssh/ssh_host_rsa_key
RUN ssh-keygen -q -N "" -t ecdsa -f /etc/ssh/ssh_host_ecdsa_key
RUN ssh-keygen -q -N "" -t ed25519 -f /etc/ssh/ssh_host_ed25519_key
RUN sed -ri 's/session    required     pam_loginuid.so/#session    required     pam_loginuid.so/g' /etc/pam.d/sshd
ENV JAVA_HOME="/usr/java/jdk1.8.0_131"

RUN echo "export PATH=/usr/local/bin/groovy/bin:$PATH" >> /etc/bashrc

# Download and install openJDK
COPY config/install-openJDK.sh .
RUN chmod +x install-openJDK.sh && ./install-openJDK.sh

RUN wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Groovy/2.5.6/apache-groovy-binary-2.5.6.zip \
    && unzip apache-groovy-binary-2.5.6.zip -d /usr/local/bin/ \
    && ln -s /usr/local/bin/groovy-2.5.6/bin/groovy /usr/local/bin/groovy \
    && groovy -v \
    && rm /apache-groovy-binary-2.5.6.zip \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/3.3.9/apache-maven-3.3.9-bin.tar.gz \
    && tar xzvf apache-maven-3.3.9-bin.tar.gz -C /usr/local \
    && ln -s /usr/local/apache-maven-3.3.9/bin/mvn /usr/bin/mvn \
    && rm /apache-maven-3.3.9-bin.tar.gz \
    && mkdir -p /opt/apps/BullseyeCoverage \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Bullseye/8.15.24/BullseyeCoverage-8.15.24-Linux-x64.tar \
    && tar -C /opt/apps/BullseyeCoverage -xvf /BullseyeCoverage-8.15.24-Linux-x64.tar \
    && chown -R orbit:orbit /opt/apps/BullseyeCoverage \
    && cd /opt/apps/BullseyeCoverage && ln -s BullseyeCoverage-8.15.24  current \
    && cd \
    && /opt/apps/BullseyeCoverage/current/install --prefix /opt/apps/BullseyeCoverage/current --key 242An54rq62v09o61027jBcI4qdQ0R3Iaefg \
    && rm /BullseyeCoverage-8.15.24-Linux-x64.tar

# Add the orbit user to sudoers
RUN echo "orbit    ALL=(ALL)    NOPASSWD: ALL" >> etc/sudoers

# Standard SSH port
EXPOSE 22

#Remove parent image entrypoint
ENTRYPOINT []

# Default command
CMD ["/usr/sbin/sshd", "-D"]

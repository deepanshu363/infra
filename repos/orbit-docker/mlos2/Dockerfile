FROM artifactory.trellix.com/orbit-docker-local/orbit-base/mlos2:latest

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV npmProxy=$proxy
ENV no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal \
    UID=1000 \
    GID=1000 \
    GIT_USERNAME="Orbit Core Team" \
    GIT_EMAIL="_310343@trellix.com"
COPY ./config/MWG-InfoSec-SSL-CA.crt /usr/local/share/ca-certificates/
COPY ./config/McAfeeLLCPrivateCA.crt /usr/local/share/ca-certificates/

RUN sed -i "s|]$|]\nproxy=$proxy|g" /etc/yum.repos.d/mlos2.repo \
    && sed -i "s|mlos.corp.mcafee.com|us.slos.int.shn.io|g" /etc/yum.repos.d/mlos2.repo

# Add required packages
# Download and extract Maven package to /usr/local
# Download and install Apache Ant 1.9.4
# Download and install NodeJS v8.3.0 & Newman 3.8.0
#Installing git-lfs
# Download and install gradle 4.5.1 RUN mkdir -p /opt/apps/gradle/
RUN rpm --rebuilddb \
    && yum update -y --nogpgcheck \
    && yum install -y \
        glibc-devel \
        glibc-devel.i686 \
        libuuid-devel \
        java-1.8.0-openjdk-devel \
        java-1.7.0-openjdk-devel \
        rpm-build \
        bzip2-devel \
        zlib-devel \
        libffi-devel \
        openssl-devel \
    && wget --no-check-certificate https://kojipkgs.fedoraproject.org//packages/p7zip/16.02/10.el6/x86_64/p7zip-16.02-10.el6.x86_64.rpm \
    && rpm -ivh p7zip-16.02-10.el6.x86_64.rpm \
    && rm -f p7zip-16.02-10.el6.x86_64.rpm \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Groovy/2.5.6/apache-groovy-binary-2.5.6.zip \
    && unzip apache-groovy-binary-2.5.6.zip -d /usr/local/bin/ \
    && ln -s /usr/local/bin/groovy-2.5.6/bin/groovy /usr/local/bin/groovy \
    && groovy -v \
    && rm apache-groovy-binary-2.5.6.zip \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/3.3.9/apache-maven-3.3.9-bin.tar.gz \
    && tar -C /usr/local -zxvf apache-maven-3.3.9-bin.tar.gz \
    && ln -s /usr/local/apache-maven-3.3.9/bin/mvn /usr/bin/mvn \
    && rm apache-maven-3.3.9-bin.tar.gz \
    && mkdir -p /opt/apps/ant \
    && chown -R orbit:orbit /opt/apps/ant \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/1.9.4/apache-ant-1.9.4-bin.tar.gz \
    && su - orbit -c 'tar -C /opt/apps/ant -zxvf /apache-ant-1.9.4-bin.tar.gz' \
    && su - orbit -c 'cd /opt/apps/ant && ln -s apache-ant-1.9.4 current' \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm apache-ant-1.9.4-bin.tar.gz \
    && mkdir -p /opt/apps/nodejs \
    && chown -R orbit:orbit /opt/apps/nodejs \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Node/8.4.0/node-v8.4.0-linux-x64.tar.gz \
    && su - orbit -c 'tar -C /opt/apps/nodejs -zxvf /node-v8.4.0-linux-x64.tar.gz' \
    && su - orbit -c 'cd /opt/apps/nodejs && ln -s node-v8.4.0-linux-x64 current' \
    && su - orbit -c 'export PATH="/opt/apps/nodejs/current/bin:${PATH}" && /opt/apps/nodejs/current/bin/npm --proxy http://proxy.ess.gslb.entsec.com:9090 install -g newman' \
    && rm node-v8.4.0-linux-x64.tar.gz \
    && wget --no-check-certificate -O /opt/apps/git-lfs-2.4.0-3.el7.x86_64.rpm https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/gitlfs/2.4.0.3/git-lfs-2.4.0-3.el7.x86_64.rpm \
    && rpm --rebuilddb; rpm -ivh /opt/apps/git-lfs-2.4.0-3.el7.x86_64.rpm \
    && rm /opt/apps/git-lfs-2.4.0-3.el7.x86_64.rpm \
    && mkdir -p /opt/apps/gradle/ \
    && chown -R orbit:orbit /opt/apps/gradle/ \
    && wget --no-check-certificate https://files.orbit.corp.mcafee.com/gradle/4.5.1/gradle-4.5.1-all.zip -O /opt/apps/gradle/gradle-4.5.1-all.zip \
    && su - orbit -c 'unzip /opt/apps/gradle/gradle-4.5.1-all.zip -d /opt/apps/gradle && rm -rvf /opt/apps/gradle/gradle-4.5.1-all.zip' \
    && su - orbit -c 'cd /opt/apps/gradle && ln -s gradle-4.5.1 current' \
    && su - orbit -c 'export PATH="/opt/apps/gradle/current/bin:${PATH}"'

#Install python3
COPY config/install-python.sh /tmp
COPY config/install-python-ssl.sh /tmp
RUN chmod +x /tmp/install-python-ssl.sh /tmp/install-python.sh && /tmp/install-python-ssl.sh


# Add required environment path and variables
ADD ./config /home/orbit
RUN chown -R orbit:orbit /home/orbit \
    && echo PATH=/usr/local/git/bin:$PATH > /etc/profile \
    && chmod 600 /home/orbit/.ssh/authorized_keys

ENV HTTP_PROXY=$proxy \
    HTTPS_PROXY=${proxy}\
    https_proxy=${proxy} \
    http_proxy=${proxy}
    # Standard SSH ports
EXPOSE 22

# Default entrypoint command
CMD ["/usr/sbin/sshd", "-D"]

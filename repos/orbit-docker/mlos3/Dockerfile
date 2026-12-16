FROM artifactory.trellix.com/orbit-docker-local/orbit-base/mlos3:latest

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
RUN sed -i "s|mlos.corp.nai.org|mlos.corp.mcafee.com|g" /etc/yum.repos.d/mlos3.repo \
    && sed -i "s|]$|]\nproxy=$proxy|g" /etc/yum.repos.d/mlos3.repo \
    && sed -i "s|]$|]\nproxy=$proxy|g" /etc/yum.repos.d/centos7.repo \
    && sed -i "s|mlos.corp.mcafee.com|slos.int.shn.io|g" /etc/yum.repos.d/mlos3.repo

ARG RPM_PATH=https://artifactory.trellix.com/artifactory/ISecG-MFE-local/centos_7/os/x86_64/Packages/
COPY ./config/.bash_profile /home/orbit/.bash_profile

ENV HTTP_PROXY=$proxy \
    HTTPS_PROXY=${proxy}\
    https_proxy=${proxy} \
    http_proxy=${proxy} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

# Add required packages
# Download and extract Maven package to /usr/local
# Download and install Apache Ant 1.9.4
# Download and install Oracle JDK
RUN yum clean all \
    && yum makecache \
    && rpm --rebuilddb \
    && yum update -y \
    && yum -y install \
        glibc-devel \
        glibc-devel.i686 \
        libuuid-devel \
        rpm-build \
        yum-plugin-ovl \perl-libwww-perl \
        tar \
    && wget --no-check-certificate https://artifactory.trellix.com/artifactory/ISecG-MFE-local/centos_7/os/x86_64/Packages/perl-HTTP-Message-6.06-6.el7.noarch.rpm \
    && wget --no-check-certificate https://artifactory.trellix.com/artifactory/ISecG-MFE-local/centos_7/os/x86_64/Packages/perl-IO-HTML-1.00-2.el7.noarch.rpm \
    && wget --no-check-certificate https://artifactory.trellix.com/artifactory/ISecG-MFE-local/centos_7/os/x86_64/Packages/perl-LWP-MediaTypes-6.02-2.el7.noarch.rpm \
    && wget --no-check-certificate https://artifactory.trellix.com/artifactory/ISecG-MFE-local/centos_7/os/x86_64/Packages/perl-TimeDate-2.30-2.el7.noarch.rpm \
    && yum localinstall -y *.rpm \
    && rm -f *.rpm \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/3.3.9/apache-maven-3.3.9-bin.tar.gz \
    && tar xzvf apache-maven-3.3.9-bin.tar.gz -C /usr/local \
    && ln -s /usr/local/apache-maven-3.3.9/bin/mvn /usr/bin/mvn \
    && rm /apache-maven-3.3.9-bin.tar.gz \
    && mkdir -p /opt/apps/ant \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/1.9.4/apache-ant-1.9.4-bin.tar.gz \
    && tar -C /opt/apps/ant -zxvf /apache-ant-1.9.4-bin.tar.gz \
    && cd /opt/apps/ant && ln -s apache-ant-1.9.4 current \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm /apache-ant-1.9.4-bin.tar.gz \
    && wget --no-cookies --no-check-certificate --header "Cookie: gpw_e24=http%3A%2F%2Fwww.oracle.com%2F; oraclelicense=accept-securebackup-cookie" \
    "http://download.oracle.com/otn-pub/java/jdk/8u131-b11/d54c1d3a095b4ff2b6607d096fa80163/jdk-8u131-linux-x64.rpm" && rpm --rebuilddb; yum localinstall -y jdk-8u131-linux-x64.rpm \
    && rm jdk-8u131-linux-x64.rpm \
    #The mlos repository does not have a valid python3 package. We need to download it from centos repository
    && sudo yum install python3 -y --nogpgcheck --disablerepo=mlos* --enablerepo=centos*

# Download and install NodeJS v8.3.0 & Newman 3.8.0
    RUN mkdir -p /opt/apps/nodejs \
    && chown -R orbit:orbit /opt/apps/nodejs \
    && su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url https://artifactory.trellix.com/artifactory/orbit-docker-depend-local/npm/node-v8.4.0-linux-x64.tar.gz --output /opt/apps/nodejs/node-v8.4.0-linux-x64.tar.gz" \
    && su - orbit -c 'tar -C /opt/apps/nodejs -zxvf /opt/apps/nodejs/node-v8.4.0-linux-x64.tar.gz' \
    && su - orbit -c 'cd /opt/apps/nodejs && ln -s node-v8.4.0-linux-x64 current' \
    && su - orbit -c 'export PATH="/opt/apps/nodejs/current/bin:${PATH}" && /opt/apps/nodejs/current/bin/npm --proxy http://proxy.ess.gslb.entsec.com:9090 install -g newman' \
    && su - orbit -c 'rm /opt/apps/nodejs/node-v8.4.0-linux-x64.tar.gz'
# Standard SSH port
EXPOSE 22
# Download and install Bullseye
COPY config/install-bullseye.sh .
RUN chmod +x install-bullseye.sh && ./install-bullseye.sh

#Install groovy
#Install git 2.21
#Install git-lfs
RUN su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url https://artifactory.trellix.com/artifactory/orbit-docker-depend-local/git/git-2.21.0.tar.gz --output /tmp/git-2.21.0.tar.gz" \
    && tar -C /tmp/ -zxvf /tmp/git-2.21.0.tar.gz \
    && yum install -y \
        build-essential \
        bzip2-devel \
        curl-devel \
        expat-devel \
        gettext-devel \
        openssl-devel \
        openssl11-devel \
        sqlite-devel \
        zlib-devel \
        libffi-devel \
        gcc perl-ExtUtils-MakeMaker \
    && cd /tmp/git-2.21.0 && make prefix=/usr/local/git all && make prefix=/usr/local/git install \
    && yum remove -y \
        curl-devel \
        expat-devel \
        gettext-devel \
        perl-ExtUtils-MakeMaker \
    && rm -rf /tmp/git-2.21.0.tar.gz \
    && rm -rf /tmp/git-2.21.0 \
    && su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url https://artifactory.trellix.com/artifactory/orbit-docker-depend-local/git/git-lfs-2.4.0-1.el6.x86_64.rpm --output /tmp/git-lfs-2.4.0-1.el6.x86_64.rpm" \
    && rpm --rebuilddb; yum localinstall -y /tmp/git-lfs-2.4.0-1.el6.x86_64.rpm \
    && rm /tmp/git-lfs-2.4.0-1.el6.x86_64.rpm \
    && mkdir -p /opt/apps/gradle/ \
    && chown -R orbit:orbit /opt/apps/gradle/ \
    && wget https://files.orbit.corp.entsec.com/gradle/4.5.1/gradle-4.5.1-all.zip -O /opt/apps/gradle/gradle-4.5.1-all.zip \
    && su - orbit -c 'unzip /opt/apps/gradle/gradle-4.5.1-all.zip -d /opt/apps/gradle && rm -rvf /opt/apps/gradle/gradle-4.5.1-all.zip' \
    && su - orbit -c 'cd /opt/apps/gradle && ln -s gradle-4.5.1 current' \
    && su - orbit -c 'export PATH="/opt/apps/gradle/current/bin:${PATH}"'

#Install python3
ENV CFLAGS="-I/usr/include/openssl11"
ENV LDFLAGS="-L/usr/lib64/openssl11" 
COPY config/install-python.sh .
RUN chmod +x install-python.sh && ./install-python.sh

# Add required environment path and variables
ADD ./config /home/orbit
RUN chown -R orbit:orbit /home/orbit \
    && echo "export PATH=/usr/local/git/bin:$PATH" >> /etc/profile \
    && chmod 600 /home/orbit/.ssh/authorized_keys

# Default command
CMD ["/usr/sbin/sshd", "-D"]

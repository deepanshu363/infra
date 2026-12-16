FROM bitnami/minideb:latest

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
    GIT_EMAIL="_310343@trellix.com"


RUN export DEBIAN_FRONTEND=noninteractive

# Clean repos and update packages
RUN apt-get update -y \
    && apt-get install -y \
    openssh-server \
    cifs-utils \
    gnupg \
    default-jre \
    default-jdk
    
RUN echo "deb http://ppa.launchpad.net/webupd8team/java/ubuntu xenial main" | tee /etc/apt/sources.list.d/webupd8team-java.list \
    && echo "deb-src http://ppa.launchpad.net/webupd8team/java/ubuntu xenial main" | tee -a /etc/apt/sources.list.d/webupd8team-java.list


RUN sed -i 's|session    required     pam_loginuid.so|session    optional     pam_loginuid.so|g' /etc/pam.d/sshd
RUN mkdir -p /var/run/sshd

# Add orbit user
RUN adduser --quiet orbit \
    && echo "orbit:orbit" | chpasswd \
    && usermod -aG sudo orbit

# Add bash profile and authorized keys
RUN mkdir -p /home/orbit/.ssh
ADD ./config /home/orbit
COPY ./config/authorized_keys /home/orbit/.ssh/authorized_keys
COPY ./config/.bash_profile /home/orbit/.bash_profile

COPY ./config/MWG-InfoSec-SSL-CA.crt /usr/local/share/ca-certificates/
COPY ./config/McAfeeLLCPrivateCA.crt /usr/local/share/ca-certificates/

RUN chown orbit:orbit -R /home/orbit
RUN apt-get update -y \
    && apt-get upgrade -y \
    && apt-get install -y \
       wget \
       curl \
       php-curl \
       tar \
       zip \
       unzip \
          make \
       openjdk-8-jdk \
       xz-utils \
       libcurl4-gnutls-dev \
       libexpat1-dev \
       gettext \
       libz-dev \
       libssl-dev \
       build-essential \
       p7zip-full \
       git

RUN curl -s https://packagecloud.io/install/repositories/github/git-lfs/script.deb.sh | bash \
    && apt-get update -y \
    && apt-get install git-lfs -y \
    && git lfs install \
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

# Download and install Apache Ant 1.9.4
RUN mkdir -p /opt/apps/ant \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/1.9.4/apache-ant-1.9.4-bin.tar.gz \
    && tar -C /opt/apps/ant -zxvf /apache-ant-1.9.4-bin.tar.gz \
    && cd /opt/apps/ant && ln -s apache-ant-1.9.4 current \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm /apache-ant-1.9.4-bin.tar.gz


# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

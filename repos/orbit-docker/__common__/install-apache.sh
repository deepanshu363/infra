#!/bin/bash
OS=$(uname -s)
arch=x64

if [[ $OS != "Darwin" ]]
then
    OS_ARCH=$(uname -m)
    if [[ $OS_ARCH == "aarch64" ]] || [[ $OS_ARCH == "arm64" ]]
    then
        arch="arm64"
    fi
fi
installApache(){

    set -e
    VERSION=3.3.9
    wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Maven/$VERSION/apache-maven-$VERSION-bin.tar.gz \
    && tar xzvf apache-maven-$VERSION-bin.tar.gz -C /usr/local \
    && ln -s /usr/local/apache-maven-$VERSION/bin/mvn /usr/bin/mvn \
    && rm /apache-maven-$VERSION-bin.tar.gz
    VERSION=1.9.4
    mkdir -p /opt/apps/ant \
    && wget --no-check-certificate https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Ant/$VERSION/apache-ant-$VERSION-bin.tar.gz \
    && tar -C /opt/apps/ant -zxvf /apache-ant-$VERSION-bin.tar.gz \
    && cd /opt/apps/ant && ln -s apache-ant-$VERSION current \
    && ln -s /opt/apps/ant/current/bin/ant /usr/bin/ant \
    && rm /apache-ant-$VERSION-bin.tar.gz

}

installApache
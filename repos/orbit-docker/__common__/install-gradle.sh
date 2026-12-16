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
installGradle(){

    set -e
    VERSION=4.5.1
    mkdir -p /opt/apps/gradle/ \
    && chown -R orbit:orbit /opt/apps/gradle/ \
    && wget https://files.orbit.corp.entsec.com/gradle/$VERSION/gradle-$VERSION-all.zip -O /opt/apps/gradle/gradle-$VERSION-all.zip \
    && su - orbit -c 'unzip /opt/apps/gradle/gradle-'$VERSION'-all.zip -d /opt/apps/gradle && rm -rvf /opt/apps/gradle/gradle-'$VERSION'-all.zip' \
    && su - orbit -c 'cd /opt/apps/gradle && ln -s gradle-'$VERSION' current' \
    && su - orbit -c 'export PATH="/opt/apps/gradle/current/bin:${PATH}"'

}

installGradle
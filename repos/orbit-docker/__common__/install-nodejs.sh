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
installNodejs(){

    set -e
    VERSION=8.4.0
    mkdir -p /opt/apps/nodejs \
    && chown -R orbit:orbit /opt/apps/nodejs \
    && su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url https://artifactory.trellix.com/artifactory/orbit-docker-depend-local/npm/node-v'$VERSION'-linux-x64.tar.gz --output /opt/apps/nodejs/node-v'$VERSION'-linux-x64.tar.gz" \
    && su - orbit -c 'tar -C /opt/apps/nodejs -zxvf /opt/apps/nodejs/node-v'$VERSION'-linux-x64.tar.gz' \
    && su - orbit -c 'cd /opt/apps/nodejs && ln -s node-v'$VERSION'-linux-x64 current' \
    && su - orbit -c 'export PATH="/opt/apps/nodejs/current/bin:${PATH}" && /opt/apps/nodejs/current/bin/npm --proxy http://proxy.ess.gslb.entsec.com:9090 install -g newman' \
    && su - orbit -c 'rm /opt/apps/nodejs/node-v'$VERSION'-linux-x64.tar.gz'

}

installNodejs
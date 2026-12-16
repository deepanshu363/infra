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
installNonARMBullseye(){

    set -e
    VERSION=8.15.24
    mkdir -p /opt/apps/BullseyeCoverage
    wget https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Bullseye/$VERSION/BullseyeCoverage-$VERSION-Linux-x64.tar
    tar -C /opt/apps/BullseyeCoverage -xf /BullseyeCoverage-$VERSION-Linux-x64.tar
    chown -R orbit:orbit /opt/apps/BullseyeCoverage
    cd /opt/apps/BullseyeCoverage
    ln -s BullseyeCoverage-$VERSION  current
    cd
    /opt/apps/BullseyeCoverage/current/install --prefix /opt/apps/BullseyeCoverage/current --key 242An54rq62v09o61027jBcI4qdQ0R3Iaefg
    rm /BullseyeCoverage-$VERSION-Linux-x64.tar
    echo "Successfully installed Bullseye $VERSION"

}

installARMBullseye(){

    set -e
    VERSION=9.0.7
    mkdir -p /opt/apps/BullseyeCoverage
    wget https://orbitfilemaster.orbit.corp.entsec.com/FileMaster/Linux/Applications/Bullseye/$VERSION/arm/BullseyeCoverage-$VERSION-Linux-arm64.tar.xz
    tar -C /opt/apps/BullseyeCoverage -xf /BullseyeCoverage-$VERSION-Linux-arm64.tar.xz
    chown -R orbit:orbit /opt/apps/BullseyeCoverage
    cd /opt/apps/BullseyeCoverage
    ln -s BullseyeCoverage-$VERSION  current
    cd
    /opt/apps/BullseyeCoverage/current/install --prefix /opt/apps/BullseyeCoverage/current --key aKUEHJA8ekxa97udjayk1wfK7na13EsQIdHPM3BKHZsj
    rm /BullseyeCoverage-$VERSION-Linux-arm64.tar.xz
    echo "Successfully installed Bullseye $VERSION"


}

if [ "$arch" == "arm64" ]
then
        installARMBullseye
else
        installNonARMBullseye
fi

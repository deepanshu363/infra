#!/bin/bash
set -e
VERSION=8
OS_DISTRO="$(cat /etc/os-release)"
echo $OS_DISTRO
if [[ $OS_DISTRO == *'SLES'* || $OS_DISTRO == *'SUSE'* ]]
then
  INSTALLFILE=zulu8.86.0.25-ca-jdk8.0.452-linux_x64.tar.gz
  wget --no-check-certificate https://files.orbit.corp.entsec.com/Java/$VERSION/$INSTALLFILE
  mkdir -p /usr/java
  tar -xf $INSTALLFILE -C /usr/java/
  rm -rf /usr/java/latest /usr/java/jdk1.8.0_131 /etc/alternatives/javaws.1 /etc/alternatives/javaws /etc/alternatives/java.1 /etc/alternatives/java
  ln -s /usr/java/zulu8.86.0.25-ca-jdk8.0.452-linux_x64/bin/java /etc/alternatives/java
  ln -s /usr/java/zulu8.86.0.25-ca-jdk8.0.452-linux_x64/bin/java /usr/java/latest
  export JAVA_HOME=/usr/java/zulu8.86.0.25-ca-jdk8.0.452-linux_x64
else
  INSTALLFILE=zulu8.86.0.25-ca-jdk8.0.452-linux.x86_64.rpm
  wget --no-check-certificate https://files.orbit.corp.entsec.com/Java/$VERSION/$INSTALLFILE
  yum localinstall -y $INSTALLFILE
fi

rm $INSTALLFILE
echo "Successfully installed JAVA JDK $VERSION"

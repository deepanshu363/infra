#!/bin/bash

if [ -f /etc/os-release ]; then
    . /etc/os-release
    OS=$NAME
    VER=$VERSION_ID
elif type lsb_release >/dev/null 2>&1; then
    # linuxbase.org
    OS=$(lsb_release -si)
    VER=$(lsb_release -sr)

elif [ -f /etc/redhat-release ]; then
    # Older Red Hat, CentOS, etc.
    . /etc/redhat-release
    OS=$NAME
    VER=$VERSION_ID
else
    # Fall back to uname, e.g. "Linux <version>", also works for BSD, etc.
    OS=$(uname -s)
    VER=$(uname -r)
fi
osname="$(echo $OS | tr '[A-Z]' '[a-z]')"

if [[ $osname == *"oracle"* ]]; then
  env | grep -i proxy
  bash --login -c "yum install python3 gcc-c++ make zlib-devel python3-pip -y --skip-broken --nobest"
elif [[ $osname == *"ubuntu"* || $osname == *"mint"* ]];
then
  apt-get update -y
  apt-get install -y xz-utils
  apt-get install -y curl
  apt-get install -y build-essential
  apt-get install -y gcc
  apt-get install -y make
elif [[ $osname == *"rocky"* ]];
then
  sudo yum update --exclude=kernel* -y
  sudo yum groupinstall "Development Tools" -y
elif [[ $osname == *"cent"* ]];
then
  sudo yum -y install epel-release
  sudo yum -y update --exclude=kernel*
  sudo yum -y groupinstall "Development Tools"
  sudo yum -y install openssl-devel bzip2-devel libffi-devel xz-devel
elif [[ $osname == *"fed"* ]];
then
  sudo dnf update -y
  sudo dnf install gcc -y
  sudo dnf install zlib-devel -y
elif [[ $osname == *"sles"* ]];
then
  bash --login -c "zypper install -y -t pattern devel_basis"
  if [[ $VER == *"15.1"* ]]; then
    bash --login -c "zypper install -y -t pattern devel_basis"
  elif [[ $VER == *"15.2"* ]]; then
    bash --login -c "zypper install -y -t pattern devel_basis"
  else
    bash --login -c "SUSEConnect --cleanup"
    bash --login -c "zypper install -y -t pattern devel_basis"
  fi
fi
echo "done"

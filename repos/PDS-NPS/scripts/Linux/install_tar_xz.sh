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
  bash --login -c "yum install python3 gcc-c++ make python3-pip -y --skip-broken --nobest"
elif [[ $osname == *"ubuntu"* || $osname == *"mint"* ]];
then
  apt-get update -y
  apt-get install -y install python3 g++ make python3-pip
elif [[ $osname == *"sles"* ]];
then
  bash --login -c "zypper install -y python3 gcc-c++ make python3-pip"
  if [[ $VER == *"15.1"* ]]; then	
    bash --login -c "zypper install -y python3 gcc-c++ make python3-pip"
  elif [[ $VER == *"15.2"* ]]; then	
    bash --login -c "zypper install -y python3 gcc-c++ make python3-pip"
  else
    bash --login -c "SUSEConnect --cleanup"
	bash --login -c "SUSEConnect -r CE903819A6BBC42A -e _28619b@trellix.com"
    bash --login -c "zypper install -y python3 gcc-c++ make python3-pip"
  fi
else
  env | grep -i proxy
  bash --login -c "yum update -y --exclude=kernel*"
  bash --login -c "yum install python3 gcc-c++ make python3-pip -y --skip-broken"
fi

echo "done"

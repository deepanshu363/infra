#!/bin/bash

echo
if ls /etc/*-release &>/dev/null; then
  OS=$(grep -E '^(NAME)=' /etc/*-release | cut -d'"' -f2 | xargs)
  VERSION=$(grep '^VERSION_ID=' /etc/*-release | cut -d'"' -f2 | xargs)
fi
if [ -z "$OS" ]; then
  OS=$(lsb_release -a | grep 'Distributor ID:' | cut -d ":" -f2 | xargs)
  VERSION=$(lsb_release -a | grep 'Release:' | cut -d ":" -f2 | xargs)
fi

echo "Attempting to prevent OS: '$OS' updates from changing the VERSION: '$VERSION'"
cat /etc/*-release

[ -z "$OS" ] && echo "Failed to identify OS" && exit 1
[ -z "$VERSION" ] && echo "Failed to identify VERSION" && exit 1
[[ "$VERSION" =~ "^[0-9]+([.][0-9]+)?$" ]] && echo "Invalid VERSION" && exit 1

case $OS in
CentOS*)
#  echo "Locking via yum releasever"
#  echo $VERSION >/etc/yum/vars/releasever
#  VERSION=$(grep -o "[0-9].*" /etc/system-release | awk '{ print $1 }')
#
#  # if this is centOS7X, the first command line argument should be the desired version
#  # check if there is at least one command line argument. if there is an argument, it should be the desired version number
#  if [ $# -gt 0 ]; then
#    VERSION=$1
#    echo "Overwriting version to the number passed in, desired version: $VERSION"
#  fi
#
#  echo "version = $VERSION"
#  echo $VERSION >/etc/yum/vars/releasever
#  sed -i 's/^mirrorlist/#mirrorlist/g' /etc/yum.repos.d/*.repo
#  sed -i 's/^#baseurl/baseurl/g' /etc/yum.repos.d/*.repo
#  sed -i 's#mirror\.centos#vault\.centos#g' /etc/yum.repos.d/*.repo
  ;;
Oracle*)
  echo "Configuring repo"
  yum -y install yum-utils
  minorver="$(cut -d'.' -f2 <<<"$VERSION")"
  majorver="$(cut -d'.' -f1 <<<"$VERSION")"
  
  if [ $majorver = 8 ] | [ $majorver = 9 ]
  then 
	  mainrepo=ol${majorver}_u${minorver}_baseos_base
	  latestrepo=ol${majorver}_baseos_latest
  else
	  mainrepo=ol${majorver}_u${minorver}_base
	  latestrepo=ol${majorver}_latest
  fi
  
  yum-config-manager --enable $mainrepo
  yum-config-manager --disable $latestrepo
  
  if [ $VERSION = 7.5 ]
  then
	  yum-config-manager --enable ol7_UEKR5
	  echo "ol7_UEKR5 should be enabled"
  fi
  ;;
'Red Hat'*)
  if [[ "$(uname -m)" != "aarch64" ]]; then

    rm -f /etc/yum.repos.d/vmware*.repo
    echo "Locking with subscription-manager"
    sed -i "s#^proxy_hostname.*#proxy_hostname=proxy.ess.gslb.entsec.com#g" /etc/rhsm/rhsm.conf
    sed -i "s#^proxy_port.*#proxy_port=9090#g" /etc/rhsm/rhsm.conf

	minorver="$(cut -d'.' -f2 <<<"$VERSION")"
	majorver="$(cut -d'.' -f1 <<<"$VERSION")"

  if [ $majorver = 8 ] || [ $majorver = 9 ]
  then
  echo "Running this as major version is $majorver"
	curl -L -x "http://proxy.ess.gslb.entsec.com:9090" "http://dnventrhsat1.corp.entsec.com/pub/katello-ca-consumer-latest.noarch.rpm" --output /tmp/katello-ca-consumer-latest.noarch.rpm
	yum localinstall /tmp/katello-ca-consumer-latest.noarch.rpm -y
	subscription-manager register --org Eng_Shared_Services --activationkey RHEL_Eng_Shrd_ACT_Key --force
  else

    yum update subscription-manager -y
    subscription-manager release --set=$VERSION
    if [ "${VERSION:0:1}" = "7" ]; then
      echo $VERSION > /etc/yum/vars/releasever
      repoName=rhel-7-server-rpms
      grep -i 'workstation' /etc/system-release
      if [ "$?" = "0" ]; then
        # TODO: Figure out why the workstation repos aren't available to us after subscribing
        subscription-manager attach --auto
        repoName=rhel-7-workstation-rpms
      fi
      echo "Repo Name: $repoName"
      subscription-manager repos --enable=$repoName
    fi
	fi
  else # For RH on AWS we will disable the repos
    if [[ -d /etc/yum.repos.d ]]; then
      for repo_file in /etc/yum.repos.d/*.repo; do
        if [[ -f "$repo_file" ]]; then
          echo "Disabling repos in $repo_file"
          sed -i 's/^enabled=1/enabled=0/' "$repo_file"
        fi
      done
    fi
  fi
  ;;
'Amazon Linux'*)
  echo "Truncating the machine ID to avoid DHCP issues"
  sudo truncate -s0 /etc/machine-id
  ;;
*)
  echo "Unhandled Distro! OS: '$OS', VERSION: '$VERSION'"
  exit 1
  ;;
esac

#yum -y clean all
yum clean metadata dbcache expire-cache

echo "SUCCESS"
exit 0

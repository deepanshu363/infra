#!/usr/bin/env bash

set -e

if [ -z "$1" ]; then
  echo "Usage: $0 IP_ADDRESS"
  exit 1
fi

sudo nmcli connection modify ens192 ipv4.ignore-auto-dns yes
sudo nmcli connection modify ens192 ipv4.addresses "$1/24"
sudo nmcli connection modify ens192 ipv4.gateway '10.25.128.1'
sudo nmcli connection modify ens192 ipv4.dns '10.25.84.21 10.25.84.22'
sudo nmcli connection modify ens192 ipv4.method manual
sudo nmcli connection modify ens192 ipv6.method disabled
sudo service NetworkManager restart

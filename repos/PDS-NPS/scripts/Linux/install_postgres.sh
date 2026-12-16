#!/bin/bash

if [ -f /etc/os-release ]; then
    # freedesktop.org and systemd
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

if [[ $osname == *"red hat"* ]]; then
	if [[ $VER == *"8"* ]]; then
		sudo dnf install -y https://download.postgresql.org/pub/repos/yum/reporpms/EL-8-x86_64/pgdg-redhat-repo-latest.noarch.rpm
		sudo dnf -qy module disable postgresql
		sudo dnf install -y postgresql14-server
		sudo /usr/pgsql-14/bin/postgresql-14-setup initdb
		sudo systemctl enable postgresql-14
		sudo systemctl start postgresql-14
	elif [[ $VER == *"9"* ]]; then
		sudo dnf install -y https://download.postgresql.org/pub/repos/yum/reporpms/EL-9-x86_64/pgdg-redhat-repo-latest.noarch.rpm
		sudo dnf -qy module disable postgresql
		sudo dnf install -y postgresql14-server
		sudo /usr/pgsql-14/bin/postgresql-14-setup initdb
		sudo systemctl enable postgresql-14
		sudo systemctl start postgresql-14
	fi
elif [[ $osname == *"centos"* ]]; then
	sudo yum install -y https://download.postgresql.org/pub/repos/yum/reporpms/EL-7-x86_64/pgdg-redhat-repo-latest.noarch.rpm
	sudo yum install -y postgresql14-server
	sudo /usr/pgsql-14/bin/postgresql-14-setup initdb
	sudo systemctl enable postgresql-14
	sudo systemctl start postgresql-14
fi
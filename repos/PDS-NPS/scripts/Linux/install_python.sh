#!/bin/bash
#Take the first argument
INPUT=$1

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
echo "OS:  $osname,  Version:  $VER"

PYTHON_VERSION=$(sudo bash --login -c " python3 --version")

echo $PYTHON_VERSION
echo "done"
cd #pythondir#
sudo yum install gcc -y
sudo ./configure --enable-optimizations
sudo make altinstall

if [[ $PYTHON_VERSION != *"3.8"* ]]; then
	if [[ $osname == *"amazon"* ]]; then
		sudo yum install -y amazon-linux-extras
		amazon-linux-extras | grep -i python
		sudo amazon-linux-extras enable python3.8
		sudo yum install python3.8 -y

	elif [[ $osname == *"sles"* ]]; then
	  bash --login -c "SUSEConnect -r CE903819A6BBC42A -e _28619b@trellix.com"
	  zypper install -y gcc make
	  zypper install -y zlib-devel libffi-devel readline-devel
	  zypper install -y libopenssl-devel
	  cur_dir="$PWD"
	  zypper install -y libffi-devel-gcc5 libbz2-devel libzip2 libz1 zlib-devel
	  cd "$cur_dir"
	  wget https://www.python.org/ftp/python/3.8.3/Python-3.8.3.tgz --no-check-certificate
	  tar -zxvf Python-3.8.3.tgz
	  cd Python-3.8.3
	  ./configure --enable-shared
	  make
	  make install
	  cp --no-clobber ./libpython3.8.so* /lib64/
	  chmod 755 /lib64/libpython3.8.so*
	  export LD_LIBRARY_PATH=$LD_LIBRARY_PATH:/usr/local/lib/
	  chmod -R 755 /usr/local/lib/python3.8
	  alternatives --install /usr/bin/python3 python3 /usr/local/bin/python3.8 1
	  alternatives --set python3 /usr/local/bin/python3.8
	elif [[ $osname == *"oracle"* ]]; then
		echo proxy=http://proxy.ess.gslb.entsec.com:9090 >> /etc/yum.conf
		echo http_proxy=http://proxy.ess.gslb.entsec.com:9090 >> /etc/yum.conf
		echo https_proxy=http://proxy.ess.gslb.entsec.com:9090 >> /etc/yum.conf
		if [[ $VER == *"7"* ]]; then
			if [[ $VER == *"7.6"* ]]; then
				yum install wget gcc readline readline-devel zlib zlib-devel libffi-devel openssl-devel tk tk-devel sqlite sqlite-devel bzip2 bzip2-devel xz xz-devel libuuid libuuid-devel uuid -y
				cur_dir="$PWD"
				cd "$cur_dir"
				sudo bash --login -c "curl -L -O https://www.python.org/ftp/python/3.8.3/Python-3.8.3.tgz"
				sudo tar xzf Python-3.8.3.tgz
				cd Python-3.8.3
				sudo ./configure --enable-optimizations
				sudo make altinstall
				sudo update-alternatives --install /usr/bin/python3 python3 /usr/local/bin/python3.8 1
				sudo update-alternatives --config python3 1
			else
				sudo yum-config-manager --enable ol7_latest ol7_optional_latest
				sudo yum install -y oracle-softwarecollection-release-el7
				sudo yum -y install scl-utils rh-python38
				file="/etc/profile.d/python38.sh"
				echo "source /opt/rh/rh-python38/enable" > $file
				echo "export X_SCLS=\"`scl enable rh-python38 'echo $X_SCLS'`\""
				sudo bash $file
				sudo update-alternatives --install /usr/bin/python3 python3 /usr/local/bin/python3.8 1
				sudo update-alternatives --config python3 1
			fi
		else
		  sudo yum-config-manager --enable ol8_baseos_latest
		  sudo dnf install python38 -y
		  sudo alternatives --set python3 /usr/bin/python3.8
		fi
	elif [[ $osname == *"red hat"* && "$(uname -m)" != "aarch64" ]]; then
	  if [[ "$INPUT" == "3.13" ]]; then
        sudo dnf groupinstall -y "Development Tools"
        sudo dnf install -y gcc make bzip2 bzip2-devel xz xz-devel \
            libffi-devel zlib-devel readline-devel sqlite-devel \
            tk-devel tcl-devel gdbm-devel libuuid-devel ncurses-devel

        # Build Python 3.13 from source
        cd /Users/Interop/Python-3.13.0
        sudo ./configure --enable-optimizations
        make -j"$(nproc)"
        sudo make altinstall  # installs as /usr/local/bin/python3.13
	  else
        sudo dnf groupinstall -y "Development Tools"
        sudo dnf install -y gcc make bzip2 bzip2-devel xz xz-devel \
            libffi-devel zlib-devel readline-devel sqlite-devel \
            tk-devel tcl-devel gdbm-devel libuuid-devel ncurses-devel

        # Build Python 3.13 from source
        cd /Users/Interop/Python-3.11.9
        sudo ./configure --enable-optimizations
        make -j"$(nproc)"
        sudo make altinstall  # installs as /usr/local/bin/python3.11
    fi
	fi
fi

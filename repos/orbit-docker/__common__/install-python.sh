#!/bin/bash
set -e
VERSION=3.9.18
wget --no-check-certificate https://www.python.org/ftp/python/$VERSION/Python-$VERSION.tar.xz
tar xf Python-$VERSION.tar.xz
cd Python-$VERSION
./configure --prefix=/usr/local/orbit/python $1
make altinstall
ln -s /usr/local/orbit/python/bin/python3.9 /usr/local/orbit/python/bin/python
cd ..
rm -rf Python-$VERSION*
echo "Successfully installed Python $VERSION"

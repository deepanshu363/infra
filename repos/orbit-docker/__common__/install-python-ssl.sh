#!/bin/bash
set -e
VERSION=1.1.1w
wget --no-check-certificate https://www.openssl.org/source/old/1.1.1/openssl-$VERSION.tar.gz
tar xf openssl-$VERSION.tar.gz
cd openssl-$VERSION
if [[ ! -z $1 ]]; then
    ./Configure $1 --prefix=/usr/local --openssldir=/usr/local/ssl --libdir=lib shared zlib
else
    ./config --prefix=/usr/local --openssldir=/usr/local/ssl --libdir=lib shared zlib
fi
make
make install
cd ..
rm -rf openssl-$VERSION*
echo "Successfully installed OpenSSL $VERSION"
export CFLAGS="-I/usr/local/include"
export LDFLAGS="-L/usr/local/lib"
export LD_LIBRARY_PATH="$LD_LIBRARY_PATH:/usr/local/lib"
/tmp/install-python.sh

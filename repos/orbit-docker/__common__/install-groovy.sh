#!/bin/bash
wget --no-check-certificate https://files.orbit.corp.entsec.com/groovy/4.0.22/apache-groovy-sdk-4.0.22.zip
unzip apache-groovy-sdk-4.0.22.zip -d /usr/local/bin/
ln -s /usr/local/bin/groovy-4.0.22/bin/groovy /usr/local/bin/groovy
groovy -v
rm apache-groovy-sdk-4.0.22.zip

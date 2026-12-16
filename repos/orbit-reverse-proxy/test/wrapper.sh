#!/bin/bash

# ensure connections are not going through the corporate proxy
export no_proxy=.corp.entsec.com

# add a dns entry for the orbit-proxy.service container
getent hosts orbit-proxy.service | sed 's/orbit-proxy.service/jenkins.orbit.corp.entsec.com/' >> /etc/hosts

# install requests module, which is a dependency of the tests
python -m pip install --root-user-action ignore --proxy http://proxy.ess.gslb.entsec.com:9090 requests

# execute the tests
python /test/tests.py

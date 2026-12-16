## Description
Orbit reverse proxies.

This code runs on machines that sit between the users and Orbit's Jenkins master nodes.
Radar is used to obtain the IP addresses of the master nodes given the corresponding product names.
Canonical product names are lower case only.

Sample URL for the prod environment:

```
https://jenkins.orbit.corp.entsec.com/product/my_product/
```

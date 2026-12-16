# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus
FROM us.slos.int.shn.io/mlos/mini:slos1.latest
ARG credId

INCLUDE+ config/Dockerfile
INCLUDE+ config/slos/Dockerfile.before

RUN sed -i "s|baseurl=https://slos.int.shn.io/|baseurl=https://us.slos.int.shn.io/|g" /etc/yum.repos.d/slos1.repo
INCLUDE+ config/slos/Dockerfile.DNFInstall

INCLUDE+ config/slos/Dockerfile.after
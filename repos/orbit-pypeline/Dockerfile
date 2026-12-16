FROM artifactory.trellix.com/orbit-dockerhub-remote/python:3.9.18-alpine

ARG ORBIT_PYPELINE_VERSION

COPY ./orbit /usr/local/orbit/pypeline/orbit
COPY ./netrc /usr/local/orbit/pypeline/netrc

RUN apk add --no-cache bash coreutils && \
    mkdir -p /home/jenkins/agent && \
    addgroup orbit && \
    adduser -s /bin/bash -h /home/orbit -G orbit -u 1000 orbit -D && \
    mkdir -p /usr/local/orbit/python/bin && \
    chown -R orbit:orbit /usr/local/orbit/ && \
    chmod 600 /usr/local/orbit/pypeline/netrc && \
    ln -s /usr/local/bin/python /usr/local/orbit/python/bin/python && \
    su orbit -c "NETRC=/usr/local/orbit/pypeline/netrc ORBIT_PYPELINE_VERSION=${ORBIT_PYPELINE_VERSION} /usr/local/orbit/pypeline/orbit version" && \
    rm -f /usr/local/orbit/pypeline/netrc

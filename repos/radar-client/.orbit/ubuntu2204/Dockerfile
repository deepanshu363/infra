FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2204:v1.2.0

LABEL maintainer="Orbit Core Team"

ENV HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090
ENV HTTPS_PROXY=http://proxy.ess.gslb.entsec.com:9090

# Install node.js and yarn
RUN wget https://nodejs.org/dist/v22.13.1/node-v22.13.1-linux-x64.tar.xz && \
    mkdir -p /usr/local/lib/nodejs && \
    tar -xJvf node-v22.13.1-linux-x64.tar.xz -C /usr/local/lib/nodejs && \
    ln -s /usr/local/lib/nodejs/node-v22.13.1-linux-x64/bin/node /usr/local/bin/node && \
    ln -s /usr/local/lib/nodejs/node-v22.13.1-linux-x64/bin/npm /usr/local/bin/npm && \
    ln -s /usr/local/lib/nodejs/node-v22.13.1-linux-x64/bin/npx /usr/local/bin/npx && \
    npm install -g yarn && \
    ln -s /usr/local/lib/nodejs/node-v22.13.1-linux-x64/bin/yarn /usr/local/bin/yarn

FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2204:v1.2.0

LABEL maintainer="Orbit Core Team"

ENV HTTP_PROXY="http://proxy.ess.gslb.entsec.com:9090"
ENV HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090"
ENV DEBIAN_FRONTEND=noninteractive

# Download an install packer
RUN curl "https://releases.hashicorp.com/packer/1.9.2/packer_1.9.2_linux_amd64.zip" -o "packer_1.9.2_linux_amd64.zip" && \
    unzip "packer_1.9.2_linux_amd64.zip" && \
    rm -f "packer_1.9.2_linux_amd64.zip" && \
    mv packer /usr/local/bin && \
    # Install packer plugins as orbit user
    su - orbit -c 'HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090" packer plugins install github.com/hashicorp/vsphere' && \
    su - orbit -c 'HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090" packer plugins install github.com/hashicorp/ansible' && \
    # Symlink python to python3
    ln -s /usr/bin/python3 /usr/bin/python && \
    # Install ansible as orbit user
    su - orbit -c 'python3 -m pip install --proxy http://proxy.ess.gslb.entsec.com:9090 --user ansible'

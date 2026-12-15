FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2404:v1.2.0

LABEL maintainer="Orbit Core Team"

ENV HTTP_PROXY="http://proxy.ess.gslb.entsec.com:9090"
ENV HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090"
ENV DEBIAN_FRONTEND=noninteractive

# Download an install packer
RUN curl "https://releases.hashicorp.com/packer/1.15.0/packer_1.15.0_linux_amd64.zip" -o "packer_1.15.0_linux_amd64.zip" && \
    unzip "packer_1.15.0_linux_amd64.zip" && \
    rm -f "packer_1.15.0_linux_amd64.zip" && \
    mv packer /usr/local/bin && \
    # Install packer plugins as orbit user
    su - orbit -c 'HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090" packer plugins install github.com/hashicorp/googlecompute v1.2.6' && \
    su - orbit -c 'HTTPS_PROXY="http://proxy.ess.gslb.entsec.com:9090" packer plugins install github.com/hashicorp/ansible v1.1.6' && \
    # Symlink python to python3
    ln -s /usr/bin/python3 /usr/bin/python && \
    # Install google cloud sdk
    curl https://packages.cloud.google.com/apt/doc/apt-key.gpg | sudo gpg --dearmor -o /usr/share/keyrings/cloud.google.gpg && \
    echo "deb [signed-by=/usr/share/keyrings/cloud.google.gpg] https://packages.cloud.google.com/apt cloud-sdk main" | tee -a /etc/apt/sources.list.d/google-cloud-sdk.list && \
    apt-get update && \
    apt-get install google-cloud-cli jq openjdk-17-jre -y && \
    # Install ansible
    apt-get install ansible -y

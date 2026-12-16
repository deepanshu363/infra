FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu1804:v1.2.0

MAINTAINER Orbit Core Team
ARG credId
ARG proxy=http://proxy.ess.gslb.entsec.com:9090
ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

COPY ./config/MWG-InfoSec-SSL-CA.crt /usr/local/share/ca-certificates/
COPY ./config/McAfeeLLCPrivateCA.crt /usr/local/share/ca-certificates/
COPY ./config/*.cer /usr/local/share/ca-certificates/
RUN chown orbit:orbit -R /home/orbit

RUN update-ca-certificates -v

#Install Protex Client Software
RUN su - orbit -c "curl -v -H \"X-JFrog-Art-Api: $credId\" --url https://artifactory.trellix.com/artifactory/orbit-docker-depend-local/protex/blackduck-client-linux-amd64.zip --output /tmp/blackduck-client-linux-amd64.zip" \
    && unzip /tmp/blackduck-client-linux-amd64.zip -d /tmp \
    && sh /tmp/blackduck-client-linux-amd64/blackduck-client-linux-amd64.bin -i silent \
    && bdstool usage \
    && chown -R orbit:orbit /opt/blackduck/protexIP/config \
    && rm -f /tmp/blackduck-client-linux-amd64.zip

#Add required permissions and Remove unnecessary lines from client.properties file
RUN su - orbit -c "chmod 744 -R /opt/blackduck/protexIP/config"
RUN su - orbit -c "chmod 744 /opt/blackduck/protexIP/config/client.properties"
RUN su - orbit -c "sed -i '/https.proxyPort/d' /opt/blackduck/protexIP/config/client.properties" \
    && sed -i '/https.proxyHost/d' /opt/blackduck/protexIP/config/client.properties \
    && sed -i '/socksProxyPort/d' /opt/blackduck/protexIP/config/client.properties \
    && sed -i '/http.proxyHost/d' /opt/blackduck/protexIP/config/client.properties \
    && sed -i '/http.proxyPort/d' /opt/blackduck/protexIP/config/client.properties

ENV HTTP_PROXY=$proxy
ENV HTTPS_PROXY=${HTTP_PROXY}\
    https_proxy=${HTTP_PROXY} \
    http_proxy=${HTTP_PROXY} \
    no_proxy=localhost,.orbit.corp.entsec.com,.corp.entsec.com,.trellix.com,.corp.mcafee.com,.corpzone.internalzone.com,10.25.,10.26.,10.27.,10.140.,10.45.188.,10.56.11.,10.57.,10.213.24.,.beaeng.mfeeng.org,.cda.bea.lab,.ede.bea.lab,metadata.google.internal

# Standard SSH port
EXPOSE 22 443 9000 9005

# Default command
CMD ["/usr/sbin/sshd", "-D"]

FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/ubuntu2204:v1.2.0
ENV GRADLE=gradle-7.3.3
ENV HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090
ENV HTTPS_PROXY=http://proxy.ess.gslb.entsec.com:9090
ENV JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64/

RUN wget -q https://artifactory.trellix.com/artifactory/gradle-distributions-remote-cache/$GRADLE-bin.zip && \
unzip -q $GRADLE-bin.zip && \
mv $GRADLE /opt/apps/gradle7 && \
rm -f $GRADLE-bin.zip
RUN wget --no-check-certificate https://files.orbit.corp.entsec.com/groovy/4.0.22/apache-groovy-sdk-4.0.22.zip \
    && unzip apache-groovy-sdk-4.0.22.zip -d /usr/bin/ \
    && ln -s /usr/bin/groovy-4.0.22/bin/groovy /usr/bin/groovy \
    && groovy -v \
    && rm apache-groovy-sdk-4.0.22.zip

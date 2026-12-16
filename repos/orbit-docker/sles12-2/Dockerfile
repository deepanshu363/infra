FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/sles12:v1.0.0

RUN zypper install -y \
        bison \
        gcc \
        gcc-c++ \
        glibc-32bit \
        flex \
        libbz2-devel \
        libelf-devel \
        libffi-devel \
        libuuid-devel \
        ncurses-devel \
        pam-devel \
        rpm-build \
        zlib-devel

# Download and install python, openJDK
COPY config/*.sh /tmp
RUN chmod +x /tmp/*.sh \
    && /tmp/install-python-ssl.sh \
    && rm -rf /usr/java \
    && /tmp/install-openJDK.sh
ENV JAVA_HOME="/usr/java/zulu8.86.0.25-ca-jdk8.0.452-linux_x64"
# Standard SSH port
EXPOSE 22

#Remove parent image entrypoint
ENTRYPOINT []

# Default command
CMD ["/usr/sbin/sshd", "-D"]

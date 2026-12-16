FROM artifactory.trellix.com/orbit-docker-local/orbit-slave/sles15:v1.1.0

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

COPY config/install-python.sh /tmp
COPY config/install-python-ssl.sh /tmp
RUN chmod +x /tmp/*.sh && /tmp/install-python-ssl.sh

# Standard SSH port
EXPOSE 22

#Remove parent image entrypoint
ENTRYPOINT []

# Default command
CMD ["/usr/sbin/sshd", "-D"]

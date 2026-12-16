#Get the Ubuntu Image
FROM artifactory-lvs.corpzone.internalzone.com:6561/orbit-slave/ubuntu1804:latest

# Remove other python versions and install all the required tools
RUN set -x \
        && apt-get update --fix-missing \
        && apt-get remove -y python2.7 \
        && apt-get remove -y python3.6 \
        && apt -y autoremove \
        && apt-get install -y wget python3.8 python3-pip vim\
        && ln -s /usr/bin/python3.8 /usr/bin/python \
        && python -m pip install pip --upgrade \
        && ln -s /usr/local/bin/pip3.8 /usr/bin/pip

# Install chrome
RUN echo 'deb http://dl.google.com/linux/chrome/deb/ stable main' > /etc/apt/sources.list.d/chrome.list
RUN wget -qO - http://dl.google.com/linux/linux_signing_key.pub | apt-key add -
RUN set -x \
        && apt-get update --fix-missing \
        && apt-get install -y google-chrome-stable

# Get and install chromedriver
ENV CHROMEDRIVER_DIR /chromedriver
RUN mkdir $CHROMEDRIVER_DIR

RUN wget -q --continue -P $CHROMEDRIVER_DIR "https://chromedriver.storage.googleapis.com/86.0.4240.22/chromedriver_linux64.zip"
RUN unzip $CHROMEDRIVER_DIR/chromedriver* -d $CHROMEDRIVER_DIR

#Set Env for google-chrome
ENV CHROME_BIN /usr/bin/google-chrome
RUN mv $CHROMEDRIVER_DIR/chromedriver /usr/bin/

#Log the software versions
RUN google-chrome -version \
        && chromedriver -version \
        && python --version \
        && pip --version

# Install required dependencies
RUN set -x \
        && pip install paramiko selenium requests requests_ntlm pandas xlrd pypsrp openpyxl python-jenkins markdown pdoc3 plotly pypyodbc termcolor

# Standard SSH port
EXPOSE 22

# Default command
CMD ["/usr/sbin/sshd", "-D"]

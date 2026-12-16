# .bash_profile
# Shared profile for amazon linux distro

# Get the aliases and functions
if [ -f ~/.bashrc ]; then
        . ~/.bashrc
fi

# User specific environment and startup programs

#git global username
git config --global user.name "$GIT_USERNAME"
git config --global user.email "$GIT_EMAIL"

#export path
PATH=$PATH:/usr/local/bin:$HOME/.local/bin:$HOME/bin
export M2_HOME=/usr/local/apache-maven-3.3.9
export M2=$M2_HOME/bin
ARM_JAVA_HOME=/usr/java/jdk-11.0.23+9
AMD_JAVA_HOME=/usr/java/jdk1.8.0_131
if [ -d ${ARM_JAVA_HOME} ]; then
    export JAVA_HOME=${ARM_JAVA_HOME}
fi
if [ -d ${AMD_JAVA_HOME} ]; then
    export JAVA_HOME=${AMD_JAVA_HOME}
fi
if [[ -z "${JAVA_HOME}" ]]; then
    echo "JAVA_HOME variable is not set"
fi
export PATH=$M2:$JAVA_HOME/bin:$PATH

#locale export
export LANG=en_AU.UTF-8
export PS1="\u@\h:\w> "

echo
echo "*******************************"
echo "* ORBIT CCS NODE DOCKER IMAGE *"
echo "*******************************"
echo

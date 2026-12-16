# .bash_profile

# Get the aliases and functions
if [ -f ~/.bashrc ]; then
        . ~/.bashrc
fi

# User specific environment and startup programs

#git global username
git config --global user.name "$GIT_USERNAME"
git config --global user.email "$GIT_EMAIL"

#export path
PATH=/usr/local/git/bin:$PATH:/usr/local/bin:$HOME/.local/bin:$HOME/bin
export JAVA_HOME=/usr/java/jdk1.8.0_131
export M2_HOME=/usr/local/apache-maven-3.3.9
export M2=$M2_HOME/bin
export PATH=$M2:$JAVA_HOME:$PATH

#locale export
export LANG=en_AU.UTF-8
export PS1="\u@\h:\w> "

echo
echo "**********************************"
echo "* ORBIT MLOS3 SLAVE DOCKER IMAGE *"
echo "**********************************"
echo

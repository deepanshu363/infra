#!/usr/bin/env bash

# Attempt to set APP_HOME
# Resolve links: $0 may be a link
PRG="$0"
# Need this for relative symlinks.
while [[ -h $PRG ]] ; do
    ls=`ls -ld "$PRG"`
    link=`expr "$ls" : '.*-> \(.*\)$'`
    if expr "$link" : '/.*' > /dev/null; then
        PRG="$link"
    else
        PRG=`dirname "$PRG"`"/$link"
    fi
done
SAVED="`pwd`"
cd "`dirname \"$PRG\"`/" >/dev/null
cd .. >/dev/null
APP_HOME="`pwd -P`"
cd "$SAVED" >/dev/null

unameOut="$(uname -s)"
case "${unameOut}" in
    Linux*)     PYTHON=/usr/local/orbit/python/bin/python;;
    Darwin*)    PYTHON=python3;;
    *)          PYTHON=python;;
esac
echo Running using $PYTHON
$PYTHON --version

# clean first
rm -rf "$APP_HOME/venvs" "$APP_HOME/build" "$APP_HOME/dist" "$APP_HOME/docs" "$APP_HOME/htmlcov"
# Any subsequent(*) commands which fail will cause the shell script to exit immediately
set -e
# initialise a new virtual environment
$PYTHON -m venv venvs/local
# activate the environment
if [[ -d "venvs/local/Scripts" ]] ; then
    source venvs/local/Scripts/activate
else
    source venvs/local/bin/activate
fi
# upgrade pip to make sure we have the latest version
$PYTHON -m pip install pip --upgrade --index-url=https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple
# install the dependencies
$PYTHON -m pip install -r requirements.txt
# build and package
$PYTHON setup.py bdist_wheel
# run the unit tests
$PYTHON -m pytest --cov=orbit_pypeline -o junit_family=xunit2 --junitxml testreport.xml --cov-report xml --cov-report html --cov-report term tests
# generate the docs
$PYTHON -m pydoc -w $(find orbit_pypeline -name "*.py" | sed 's/\.py$//;s/\//./g')
mkdir -p docs
mv *.html docs

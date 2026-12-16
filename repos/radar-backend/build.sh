#!/bin/bash

if [[ -z $1 ]]; then
    echo Usage: $0 IMAGE_NAME
    exit 1
fi

# Build the docker image, then load it and copy some files out of it.
# These will then be used by the build in Jenkins.
docker build -t $1 .
ID=$(docker create $1)
docker cp $ID:/build/api.json ./api.json
docker cp $ID:/build/coverage.xml ./coverage.xml
docker cp $ID:/build/TestResults.xml ./TestResults.xml

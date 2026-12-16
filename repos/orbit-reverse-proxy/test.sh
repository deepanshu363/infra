#!/bin/sh

if [ -z "$1" ]; then
    echo "Error: No image provided."
    echo "Usage: $0 <image>"
    exit 1
fi

# register clean up
cleanup() {
    EXIT_CODE=$?
    echo Cleaning up...
    docker rm -f orbit-proxy.service memcached.service test_container
    docker network rm test_network
    exit $EXIT_CODE
}
trap cleanup EXIT INT TERM
set -e

# set up and execute the tests
docker network create test_network
docker run --network test_network --name orbit-proxy.service -d \
                  -e RADAR_URL=http://test_container:8888/ \
                  -e RADAR_TOKEN=DUMMY_RADAR_TOKEN \
                  -e FLUSH_TOKEN=DUMMY_FLUSH_TOKEN \
                  -e DNS_RESOLVER=127.0.0.11 \
                   $1;
docker run --network test_network --name memcached.service -d memcached:alpine
sleep 1
docker run --network test_network --name test_container -v ./test:/test python:latest /test/wrapper.sh

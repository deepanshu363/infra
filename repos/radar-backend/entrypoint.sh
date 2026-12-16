#!/bin/bash
set -e

if [ "$1" == "migrate" ]; then
    echo "Running EF core migration bundle..."
    ./efbundle --connection "$ConnectionStrings__DefaultConnection"
else
    echo "Starting application..."
    dotnet RadarBackend.dll
fi

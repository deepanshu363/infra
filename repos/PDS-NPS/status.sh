#!/bin/bash

JAVA_PROC_COUNT=0

# List all processes | just java | exclude getversion | include and count nodeprov
JAVA_PROC_COUNT=$(ps aux | grep -i java | grep -vi "getversion" | grep -ci "nodeprov")
echo "{\"JobsInFlight\": $JAVA_PROC_COUNT}"

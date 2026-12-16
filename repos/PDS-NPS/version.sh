#!/bin/bash

tmpDir=$(mktemp -d)
unzip -qq -o /opt/PDS/NodeProv/NodeProv.zip -d "$tmpDir" 2> /dev/null

#pwd
cd $tmpDir || exit 1
#pwd

if [[ "$(pwd)" != "$tmpDir" ]]; then
  echo '{"verison": "Error"}'
  exit 2
fi
if [[ ! -f "${tmpDir}/NodeProv.jar" ]]; then
  echo '{"verison: "Error"}'
  exit 3
fi
java -cp ./NodeProv.jar com.mcafee.mis.aasdk.ProvJob --task getVersionJson

# shellcheck disable=SC2164
cd /tmp > /dev/null 2> /dev/null
rm -rf "$tmpDir" > /dev/null 2> /dev/null

ret=$?
if [[ "$ret" == 0 ]]; then
  exit 0
fi

echo '{"version": "Unknown"}'
exit 4


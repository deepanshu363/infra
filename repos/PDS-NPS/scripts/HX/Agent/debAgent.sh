#Installs xAgent for deb/dpkg based OS
#params(order specified):  agentDestFolder agentZipFile fileMask sudoPW

#Turn off xagt if it exists.  Use both viable methods to handle different linux variants
(echo "$4" | sudo -s systemctl stop xagt) || (echo "$4" | sudo -s service xagt stop)

#Go to the working agentDestFolder and unzip the agent zip file
cd "$1" || exit 1
echo "$4" | sudo -s tar -zxf "$1/$2" -C "$1"

#for each file that fits the fileMask, install it
for debfile in $3; do
  if [ ! -e "$debfile" ]; then continue; fi
  echo "$4" | sudo -s dpkg -i "$debfile"
done

#assuming all went well, we can tell xagt to ingest the config json file
echo "$4" | sudo -s /opt/fireeye/bin/xagt -i agent_config.json

#Turn the service on via which ever method is present on the linux variant
cd ~ || exit 1
(echo "$4" | sudo -s systemctl start xagt) || (echo "$4" | sudo -s service xagt start) || exit 2

exit 0
#!/bin/bash

set -e
export http_proxy='http://proxy.ess.gslb.entsec.com:9090'
export https_proxy='http://proxy.ess.gslb.entsec.com:9090'

jenkins_version="$1"
if [ -z "$jenkins_version" ]; then
  echo "Error: Jenkins version not provided."
  echo "Usage: $0 <jenkins_version>"
  exit 1
fi
echo "Packaging jenkins version ${jenkins_version}..."

# Clean the workspace
rm -rf package/plugins
mkdir -p package/plugins

# Get the latest release metadata and jar url
api_url="https://api.github.com/repos/jenkinsci/plugin-installation-manager-tool/releases/latest"
jar_url=$(curl --silent "$api_url" | jq -r '.assets[] | select(.name | endswith(".jar")) | .browser_download_url' | head -1)
if [ -z "$jar_url" ]; then
  echo "Could not find the jar file in the latest release."
  exit 1
fi

# Download the plugin manager
jar_name=$(basename "$jar_url")
if [ ! -f "$jar_name" ]; then
  echo "Downloading ${jar_url}..."
  curl --location --silent --output "$jar_name" "$jar_url"
  echo "Jar download complete."
else
  echo "Skipped jar download."
fi

# Download repo key
jenkins_rpm_key="https://pkg.jenkins.io/rpm-stable/repodata/repomd.xml.key"
curl --location --silent --output "package/repomd.xml.key" "$jenkins_rpm_key"

# Download rpm package
jenkins_rpm_name="jenkins-${jenkins_version}-1.noarch.rpm"
jenkins_rpm_path="package/${jenkins_rpm_name}"
if [ ! -f "$jenkins_rpm_path" ]; then
  echo "Downloading jenkins rpm package..."
  curl --location --silent --output "$jenkins_rpm_path" "https://pkg.jenkins.io/rpm-stable/${jenkins_rpm_name}"
  echo "Downloaded jenkins rpm package."
else
  echo "Skipped jenkins rpm download."
fi

echo "Downloading Jenkins plugins..."
java -Dhttp.proxyPort=9090 \
     -Dhttp.proxyHost=proxy.ess.gslb.entsec.com \
     -Dhttps.proxyPort=9090 \
     -Dhttps.proxyHost=proxy.ess.gslb.entsec.com \
     -jar "$jar_name" \
     --jenkins-version "$jenkins_version" \
     --plugin-download-directory "package/plugins" \
     --plugin-file "../plugins.yml"
echo "Downloaded Jenkins plugins."

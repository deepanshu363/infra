#!/bin/bash

set -e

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

# Artifactory downloads require authentication.
if [ -z "$ARTIFACTORY_USERNAME" ] || [ -z "$ARTIFACTORY_PASSWORD" ]; then
  echo "Error: ARTIFACTORY_USERNAME and ARTIFACTORY_PASSWORD must be set."
  exit 1
fi
artifactory_url="https://artifactory.trellix.com/artifactory"
maven_repo="${artifactory_url}/approved-maven-jenkins-remote"
rpm_repo="${artifactory_url}/approved-jenkins-rpm-remote"
updates_repo="${artifactory_url}/approved-jenkins-updates-remote"
plugin_manager_path="io/jenkins/plugin-management/plugin-management-cli"

# Resolve the latest released version from Artifactory's maven metadata
metadata_url="${maven_repo}/${plugin_manager_path}/maven-metadata.xml"
echo "Downloading ${metadata_url}..."
plugin_manager_version=$(curl --silent --show-error --fail --noproxy artifactory.trellix.com \
  --user "${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
  "$metadata_url" \
  | grep -oE '<release>[^<]+' | sed 's/<release>//')
if [ -z "$plugin_manager_version" ]; then
  echo "Could not determine the plugin manager version from Artifactory."
  exit 1
fi

# Download the plugin manager
jar_name="plugin-management-cli-${plugin_manager_version}.jar"
jar_url="${maven_repo}/${plugin_manager_path}/${plugin_manager_version}/${jar_name}"
if [ ! -f "$jar_name" ]; then
  echo "Downloading ${jar_url}..."
  curl --location --silent --show-error --fail --noproxy artifactory.trellix.com \
    --user "${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
    --output "$jar_name" "$jar_url"
  echo "Jar download complete."
else
  echo "Skipped jar download."
fi

# Download repo key
jenkins_rpm_key="${rpm_repo}/repodata/repomd.xml.key"
echo "Downloading ${jenkins_rpm_key}..."
curl --location --silent --show-error --fail --noproxy artifactory.trellix.com \
  --user "${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
  --output "package/repomd.xml.key" "$jenkins_rpm_key"

# Download rpm package
jenkins_rpm_name="jenkins-${jenkins_version}-1.noarch.rpm"
jenkins_rpm_url="${rpm_repo}/${jenkins_rpm_name}"
jenkins_rpm_path="package/${jenkins_rpm_name}"
if [ ! -f "$jenkins_rpm_path" ]; then
  echo "Downloading ${jenkins_rpm_url}..."
  curl --location --silent --show-error --fail --noproxy artifactory.trellix.com \
    --user "${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
    --output "$jenkins_rpm_path" "$jenkins_rpm_url"
  echo "Downloaded jenkins rpm package."
else
  echo "Skipped jenkins rpm download."
fi

# Download the update center metadata, preseeded as updates/default.json in the template
update_center_url="${updates_repo}/dynamic-stable-${jenkins_version}"
echo "Downloading ${update_center_url}/update-center.actual.json..."
curl --location --silent --show-error --fail --noproxy artifactory.trellix.com \
  --user "${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
  --output "package/update-center.json" "${update_center_url}/update-center.actual.json"

echo "Downloading Jenkins plugins..."
java -jar "$jar_name" \
     --jenkins-version "$jenkins_version" \
     --jenkins-update-center "${update_center_url}/update-center.json" \
     --jenkins-experimental-update-center "${updates_repo}/experimental/update-center.json" \
     --jenkins-plugin-info "${updates_repo}/plugin-versions.json" \
     --jenkins-update-center-download-url "${updates_repo}/download/plugins" \
     --credentials "artifactory.trellix.com:${ARTIFACTORY_USERNAME}:${ARTIFACTORY_PASSWORD}" \
     --plugin-download-directory "package/plugins" \
     --plugin-file "../plugins.yml"
echo "Downloaded Jenkins plugins."

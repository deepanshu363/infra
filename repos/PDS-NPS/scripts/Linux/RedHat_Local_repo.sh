#!/bin/bash

echo "Starting system cleanup with a 20-second limit per command..."

# 1. Clean YUM cache
timeout 20s yum clean all 

# 2. Forcefully remove all subscriptions
# Added '|| true' to ensure the script continues even if timeout kills the process
timeout 20s sudo subscription-manager remove --all || echo "Subscription remove timed out, skipping..."

# 3. Unregister the system
timeout 20s sudo subscription-manager unregister || echo "Subscription unregister timed out, skipping..."

# 4. Clean subscription local data
timeout 20s sudo subscription-manager clean || echo "Subscription clean timed out, skipping..."

# 5. Remove the redhat.repo file (This is local and instant)
sudo rm -rf /etc/yum.repos.d/redhat.repo

echo "Cleanup process finished or skipped due to timeout."

REPO_PATH="/etc/yum.repos.d/redhat.repo"

#http://rhel-repo.cda.bea.lab/repos/rhel9/AppStream/repodata/repomd.xml

echo "Detecting OS Version..."
if ls /etc/*-release &>/dev/null; then
  VERSION=$(grep '^VERSION_ID=' /etc/*-release | cut -d'"' -f2 | xargs)
fi

# Fallback if version detection failed
if [ -z "$VERSION" ]; then
  VERSION=$(hostnamectl | grep "Operating System" | grep -oE '[0-9]+\.[0-9]+')
fi

# Extract the Major Version (e.g., 8, 9, or 10)
MAJOR_V="${VERSION:0:1}"
# Handle version 10 specifically if the string length differs
[[ "$VERSION" =~ ^10 ]] && MAJOR_V="10"

echo "Major Version identified as: $MAJOR_V"


if [ "$MAJOR_V" = "7" ]; then
cat <<EOF > $REPO_PATH
[rhelx86_64-baseos-rpms]
name = Red Hat Server 7 for x86_64 - BaseOS (RPMs)
baseurl = http://rhel-repo.cda.bea.lab/repos/rhel7/
enabled = 1
gpgcheck = 1
gpgkey=file:///etc/pki/rpm-gpg/RPM-GPG-KEY-redhat-release
EOF

else
cat <<EOF > $REPO_PATH
[rhelx86_64-baseos-rpms]
name = Red Hat Enterprise Linux for x86_64 - BaseOS (RPMs)
baseurl = http://rhel-repo.cda.bea.lab/repos/rhel${MAJOR_V}/BaseOS/
enabled = 1
gpgcheck = 1
gpgkey=file:///etc/pki/rpm-gpg/RPM-GPG-KEY-redhat-release

[rhelx86_64-appstream-rpms]
name = Red Hat Enterprise Linux for x86_64 - AppStream (RPMs)
baseurl = http://rhel-repo.cda.bea.lab/repos/rhel${MAJOR_V}/AppStream/
enabled = 1
gpgcheck = 1
gpgkey=file:///etc/pki/rpm-gpg/RPM-GPG-KEY-redhat-release
EOF
fi

echo "Repository file created at $REPO_PATH"
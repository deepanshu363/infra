#!/bin/bash

# Silently installs a .dmg
#
# Usage
# $ dmginstall [dmg_file]
#
# For example, for installing googlechrome.dmg
# $ dmginstall /tmp/Interop/googlechrome.dmg
#
# TODO?
# - handle .zip (or .tar.gz?) files as well


if [[ $# -lt 1 ]]; then
  echo "Usage: dmginstall [dmg_file]"
  exit 1
fi

apps_folder='/Applications'
dmg_file=$*

echo "Mounting image..."
volume=`hdiutil mount $dmg_file -mountrandom /Volumes | tail -n1 | perl -nle '/(\/Volumes\/[^ ]+)/; print $1'`
echo "Image mounted to $volume"

# Locate .app folder or .pkg and proceed
app=`find $volume/. \( -name "*.app" -o -name "*.pkg" \) -maxdepth 1 -print0`

if [[ "$app" == *app ]]
then
	app_name = `echo $app | awk -F/ '{print $NF}'`
	echo "Copying $app_name into $apps_folder..."
	cp -R "$app" $apps_folder
elif [[ "$app" == *pkg ]]
then
	echo "Installing the pakcage $app.."
	sudo installer -pkg "$app" -target "/"
else
	echo "ERROR : Not able to determine whether the dmg contains an app or a pkg"
fi

# Unmount volume
echo "Unmounting volume $volume ..."
hdiutil unmount $volume -quiet

echo "Done!"

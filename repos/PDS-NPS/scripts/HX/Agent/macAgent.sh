#Installs xAgent for mac OS
#params(order specified):  agentDestFolder agentZipPath fileMask sudoPW

hdiutil attach "$1/$2" -verbose || exit 2
sync
cd "/Volumes/FireEye Agent" || exit 1
for pkgfile in $3; do
if test -f "$pkgfile"; then
  echo "$4" |  sudo -s installer -verbose -allowUntrusted -pkg "$pkgfile" -target /Applications
  sync
else
  exit 3;
fi
done
cd ~ || exit 1
hdiutil detach "/Volumes/FireEye Agent"
sync
exit 0
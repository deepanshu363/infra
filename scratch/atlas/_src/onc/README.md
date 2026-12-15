# node-release-docs
Houses the change.log and summary.log for each Orbit build node.

### Useful commands
Modify all files of a type/name
```
find . -type f -iname "change.log" -exec echo "Example: Date - Jira - User - Description of Change" >> {} \;
```
Download and activate the pull.sh script (if needed)
```
curl https://orbitfilemaster.corpzone.internalzone.com/pull.sh --output pull.sh
chmod +x pull.sh
vi pull.sh
:set ff=unix
:x
./pull.sh
```

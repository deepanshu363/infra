# orbit-pypeline

[Back to index](../README.md)

## avscan

Commands for avscan

### Usage

To see all options:
```sh
orbit avscan --help
```

### Scan locations

You can scan one or many locations using the scan_location command. 
The parameters are a list of locations (-l) and output log location (-o):

```
orbit avscan scan_location -l C:\folderToBeScanned C:\FileToBeScanned.pdf -o C:\avscan.log
```

### Scan workspace

You can scan a workspace using the scan_workspace command. 
This will update the AVScan status in [Radar](radar.md) for the specified node. 
If the logs are to be uploaded to Artifactory the username and password environment variables must be set - ARTIFACTORY_USERNAME and ARTIFACTORY_PASSWORD.
The parameters are Radar environment (-E), node id (-i), workspace (-w), output log location (-o), (Optional) Artifactory repository url (-a) and (Optional) CDA job GUID (-j):

```
orbit -L DEBUG avscan scan_workspace --nodeId 107 -E prod -w E:\workspace -o E:\workspace.log -a https://artifactory.trellix.com/artifactory/isecg-test-appbuild-local/Radar_Backend_1.0.0/b276/ -j fbc3b69c-cc16-4491-bd65-1ab4019b19fa
```

### Override variables

If you do not wish to use the default you can override one or all of the following environment variables:

* Avscan binary file

```sh
SET AVSCAN_BIN_LOCATION=C:\Tools\VSCL\scan.exe
```

* Avscan flags

  **Note:** {LOGFILE} and {DATFILE} are variables that get substituted during runtime

```sh
SET AVSCAN_FLAGS=/AFC 512 /UNZIP /SUB /WINMEM /ALL /REPORT {LOGFILE} /DRIVER {DATFILE}
```

* DATs temporary folder

```sh
SET AVSCAN_DAT_CACHE_FOLDER=C:\Temp\Dats
```

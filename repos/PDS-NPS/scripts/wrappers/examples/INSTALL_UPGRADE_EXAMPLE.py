import urllib
import json

# IMPORTANT NOTES FOR INSTALL/UPGRADE TEST AUTOMATION:
#
# All extensions/packages/applications must be included in the Config for them to show up in the query calls below
# or used in checking in and deploying/installing.
#
# Best practice is to include all of the items that you need for testing in th Config but don't drag them to machines
# for deployment.
#
# For an Install/Upgrade type test it is probably best to configure the endpoints to have no McAfee products so that
# it is easy to revert to a clean environment from an end point perspective(but still have services deployed).
# --- SEE SNAPSHOTS_EXAMPLE.py for examples on reverting and snapshot management. ---
#


# ------------------- GET /PodMgmt/GetExtensions -------------------
# Params: productName(Required), prodcutVersion(Optional), extensionName(Optional), extensionVersion(Optional)
#
# returns a list of ePO Extensions as AppLayerItems objects with format:
#
# { "path": "extensions\\DXLBrokerMgmt_3.0.0_Build_334_Package_1_(ENU-LICENSED-RELEASE-BRANCH).zip",
# "extensionName": "DXLBrokerMgmt", "skipPackageCheckIn": false, "attrs": [], "options": [], "version": "3.0.0.334.1",
# "skipVerification": false, "deploymentType": "EXTENSION", "packageVersion": null, "buildNumber": null,
# "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.0.0.ver\\English\\334.bld\\Package_1",
# "commandLineParams": null, "CDAProductId": 593, "extensionVersion": "3.0.0.334", "name": "DXL", "productCode": null,
# "skipVersionCheck": false, "roleType": null, "applicationName": null, "packageName": null,
# "artifactVersion": "3.0.0.334.1", "artifactId": "DXLBrokerMgmt" }
#
url = "http://localhost:7071/v1/PodMgmt/GetExtensions?productName=DXL"
status_response = urllib.urlopen(url)
# load the json string into an object
extensions = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----All extensions for DXL-----"
for e in extensions:
    print e.get('extensionName') + " " + e.get('version')
print "\r\n"

# ------------------- GET /PodMgmt/GetExtensions -------------------
# ------------------- Optional Filters -------------------
#
# Params: productName(Required), prodcutVersion(Optional), extensionName(Optional), extensionVersion(Optional)
#
# returns a list of ePO Extensions as AppLayerItems objects with format:
#
# { "path": "extensions\\DXLBrokerMgmt_3.0.0_Build_334_Package_1_(ENU-LICENSED-RELEASE-BRANCH).zip",
# "extensionName": "DXLBrokerMgmt", "skipPackageCheckIn": false, "attrs": [], "options": [], "version": "3.0.0.334.1",
# "skipVerification": false, "deploymentType": "EXTENSION", "packageVersion": null, "buildNumber": null,
# "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.0.0.ver\\English\\334.bld\\Package_1",
# "commandLineParams": null, "CDAProductId": 593, "extensionVersion": "3.0.0.334", "name": "DXL", "productCode": null,
# "skipVersionCheck": false, "roleType": null, "applicationName": null, "packageName": null,
# "artifactVersion": "3.0.0.334.1", "artifactId": "DXLBrokerMgmt" }
#
url = "http://localhost:7071/v1/PodMgmt/GetExtensions?productName=DXL&productVersion=3.0.0.334&extensionName=DXLBrokerMgmt&extensionVersion=3.0.0.334"
status_response = urllib.urlopen(url)
# load the json string into an object
extensions = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----All Extensions that match DXL 3.0.0.334 DXLBrokerMgmt 3.0.0.334-----"
for e in extensions:
    print e.get('extensionName') + " " + e.get('version')
print "\r\n"

# ------------------- POST /PodMgmt/CheckInExtension -------------------
#
# Params: productName(Required), prodcutVersion(Required), extensionName(Optional), extensionVersion(Optional)
# data(json)
#
# Pass in the json data returned from one of the queries above or build your own json(required items listed below):
#
# { "name": "DXL", "version": "3.0.0.334.1", "extensionName": "DXLBrokerMgmt", "extensionVersion": "3.0.0.334" }
#

# Ideally you will order the AppLayerItems in the configs in a way that you can do something like below to get the first
# item that you need to install and then just change the index for each item in the upgrade scenario - SEE the above
# examples to figure out how to get a list of a specific extension with the different versions

# extensions is already populated from the example above so just use the values that it alread has
print extensions[0].get('name')
print extensions[0].get('version')
print extensions[0].get('extensionName')
print extensions[0].get('extensionVersion')

# --- SEE POD_INFO_EXAMPLE for getting the ePO host information
url = "http://localhost:7071/v1/PodInfo/GetMachines?roleType=EPO"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

ePOHostName = machines[0].get('hostName')
print ePOHostName

url = "http://localhost:7071/v1/PodMgmt/CheckInExtension?ePOHostName={0}".format(ePOHostName)
# this would be how to construct this by hand
#  data = {"name": name, "version": version, "extensionName": extensionName, "extensionVersion": extensionVersion}
#  jsondata = json.dumps(data)

# instead we can just pass the data we recieved from the query above
status_response = urllib.urlopen(url, data=json.dumps(extensions[0]))

# load the json string into an object
result = json.loads(status_response.read())  # returns a json encapsulated boolean

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the result
if result:
    print "-----Successfully checked in extension-----"
else:
    print "-----Failed to check in extension. See AASDK Logs.-----"
print "\r\n"


# ------------------- GET /PodMgmt/GetPackages -------------------
# Params: productName(Required), prodcutVersion(Optional), packageName(Optional), packageVersion(Optional)
#
# returns a list of ePO Packages as AppLayerItems objects with format:
#
# {"path": "DXL_3.1.0_Build_580_Package_1_(ENU-LICENSED-RELEASE-MAIN).zip", "extensionName": null,
# "skipPackageCheckIn": false, "attrs": ["ENDPOINT","WINDOWS","LINUX"], "options": [], "version": "3.1.0.580",
# "skipVerification": false, "deploymentType": "PACKAGE", "packageVersion": "3.1.0", "buildNumber": "580",
# "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.1.0.ver\\English\\580.bld\\Package_1", "commandLineParams": null,
# "CDAProductId": 552, "extensionVersion": null, "name": "DXL", "productCode": "DXL_____1000",
# "skipVersionCheck": false, "roleType": null, "applicationName": null, "packageName": "DXL_____1000",
# "artifactVersion": "3.1.0.580.1", "artifactId": "DXL_____1000"}
#
url = "http://localhost:7071/v1/PodMgmt/GetPackages?productName=DXL"
status_response = urllib.urlopen(url)
# load the json string into an object
packages = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----All packages for DXL-----"
for p in packages:
    print p.get('packageName') + " " + p.get('version')
print "\r\n"


# ------------------- GET /PodMgmt/GetPackages -------------------
# ------------------- Optional Filters -------------------
# Params: productName(Required), prodcutVersion(Optional), packageName(Optional), packageVersion(Optional)
#
# returns a list of ePO Packages as AppLayerItems objects with format:
#
# {"path": "DXL_3.1.0_Build_580_Package_1_(ENU-LICENSED-RELEASE-MAIN).zip", "extensionName": null,
# "skipPackageCheckIn": false, "attrs": ["ENDPOINT","WINDOWS","LINUX"], "options": [], "version": "3.1.0.580",
# "skipVerification": false, "deploymentType": "PACKAGE", "packageVersion": "3.1.0", "buildNumber": "580",
# "folder": "\\\\packagemaster.corp.nai.org\\DXL\\3.1.0.ver\\English\\580.bld\\Package_1", "commandLineParams": null,
# "CDAProductId": 552, "extensionVersion": null, "name": "DXL", "productCode": "DXL_____1000",
# "skipVersionCheck": false, "roleType": null, "applicationName": null, "packageName": "DXL_____1000",
# "artifactVersion": "3.1.0.580.1", "artifactId": "DXL_____1000"}
#
url = "http://localhost:7071/v1/PodMgmt/GetPackages?productName=DXL&productVersion=3.1.0.580&packageName=DXL_____1000&packageVersion=3.1.0"
status_response = urllib.urlopen(url)
# load the json string into an object
packages = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----All packages for DXL that match DXL 3.1.0.580 DXL_____1000 3.1.0-----"
for p in packages:
    print p.get('packageName') + " " + p.get('version')
print "\r\n"


# ------------------- POST /PodMgmt/CheckInPackage -------------------
# Params: ePOHostName(Required), branch(Optional) defaults to Current
#
# Pass in the json data returned from one of the queries above or build your own json(required items listed below):
#
# { "name": "DXL", "version": "3.1.0.580", "packageName": "DXL_____1000", "packageVersion": "3.1.0" }
#

# packages is already populated from the example above so just use the values that it alread has
print packages[0].get('name')
print packages[0].get('version')
print packages[0].get('packageName')
print packages[0].get('packageVersion')

# --- SEE POD_INFO_EXAMPLE for getting the ePO host information
url = "http://localhost:7071/v1/PodInfo/GetMachines?roleType=EPO"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

ePOHostName = machines[0].get('hostName')
print ePOHostName

# this would be how to construct this by hand
#  data = { "name": "DXL", "version": "3.1.0.580", "packageName": "DXL_____1000", "packageVersion": "3.1.0" }
#  jsondata = json.dumps(data)

# instead we can just pass the data we recieved from the query above
url = "http://localhost:7071/v1/PodMgmt/CheckInPackage?ePOHostName={0}".format(ePOHostName)
status_response = urllib.urlopen(url, data=json.dumps(packages[0]))
# load the json string into an object
result = json.loads(status_response.read())  # returns a json encapsulated boolean

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the result
if result:
    print "-----Successfully checked in package-----"
else:
    print "-----Failed to check in package. See AASDK Logs.-----"
print "\r\n"


# ------------------- POST /PodMgmt/DeployPackageToEndPoints -------------------
# Params: ePOHostName(Required), branch(Optional) defaults to Current
#
# Pass in the json data returned from one of the queries above or build your own json(required items listed below):
# Optionally pass in a list of machines to deploy to. Defaults to all client machines.
#
# { "machines": [ "JN2W7X64", "JN2W7X86" ] "name": "DXL", "version": "3.1.0.580", "packageName": "DXL_____1000", "packageVersion": "3.1.0" }
#

# packages is already populated from the example above so just use the values that it alread has
print packages[0].get('name')
print packages[0].get('version')
print packages[0].get('packageName')
print packages[0].get('packageVersion')

# --- SEE POD_INFO_EXAMPLE for getting the ePO host information
url = "http://localhost:7071/v1/PodInfo/GetMachines?roleType=EPO"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

ePOHostName = machines[0].get('hostName')
print ePOHostName

# this would be how to construct this by hand
#  data = { "machines": [ "JN2W7X64", "JN2W7X86" ] "name": "DXL", "version": "3.1.0.580", "packageName": "DXL_____1000", "packageVersion": "3.1.0" }
#  jsondata = json.dumps(data)

# instead we can just pass the data we recieved from the query above
url = "http://localhost:7071/v1/PodMgmt/DeployPackageToEndPoints?ePOHostName={0}".format(ePOHostName)
status_response = urllib.urlopen(url, data=json.dumps(packages[0]))
# load the json string into an object
result = json.loads(status_response.read())  # returns a json encapsulated boolean

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the result
if result:
    print "-----Successfully deployed package-----"
else:
    print "-----Failed to deploy package. See AASDK Logs.-----"
print "\r\n"

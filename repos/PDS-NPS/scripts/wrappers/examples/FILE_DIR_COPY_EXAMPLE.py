import urllib
import json
import os


# ------------------- POST /Remoting/UploadFile -------------------
#
# Params: hostName(Required)
# data(json)(Required)
#
# returns a JSON encapsulated boolean
#
# data: { sourceFile = "C:\tmp\myfile.txt", destinationFile = "C:\mydir\myfile.txt" }
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# generate a file to use, we will use this file location for source and destination
sourceDestFile = "C:\\tmp\\myfile.txt"
if not os.path.isdir(os.path.dirname(sourceDestFile)):
    os.makedirs(os.path.dirname(sourceDestFile))
f = open(sourceDestFile, "wb")
f.write(os.urandom(1024 * 100))
f.close()

# upload the file
url = "http://localhost:7071/v1/Remoting/UploadFile?hostName={0}".format(machines[0]['hostName'])
fileinfo = {"sourceFile": sourceDestFile, "destinationFile": sourceDestFile}
status_response = urllib.urlopen(url, data=json.dumps(fileinfo))

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

print "-----Upload Results-----"
# check the exit code
if not result:
    print "Upload was not successful"
else:
    print "Upload was successful"
print "\n"


# ------------------- POST /Remoting/DownloadFile -------------------
#
# Params: hostName(Required)
# data(json)(Required)
#
# returns a JSON encapsulated boolean
#
# data: { sourceFile = "C:\tmp\myfile.txt", destinationFile = "C:\tmp\myfile.txt" }
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

newDestFile = "C:\\tmp\\myfile123.txt"

# download the file that we already copied over from above
url = "http://localhost:7071/v1/Remoting/UploadFile?hostName={0}".format(machines[0]['hostName'])
fileinfo = {"sourceFile": sourceDestFile, "destinationFile": newDestFile}
status_response = urllib.urlopen(url, data=json.dumps(fileinfo))

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

print "-----Download Results-----"
# check the exit code
if not result:
    print "Download was not successful"
else:
    print "Download was successful"
print "\n"


# ------------------- POST /Remoting/UploadDirectory -------------------
#
# Params: hostName(Required)
# data(json)(Required)
#
# returns a JSON encapsulated boolean
#
# data { sourceDir = "C:\\tmp\\stuff", destinationDir = "C:\\tmp\\stuff" }
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# generate a file to use, we will use this file location for source and destination
sourceDestFile = "C:\\tmp\\stuff\\myfile.txt"
sourceDestDir = "C:\\tmp\\stuff"
if not os.path.isdir(os.path.dirname(sourceDestFile)):
    os.makedirs(os.path.dirname(sourceDestFile))
f = open(sourceDestFile, "wb")
f.write(os.urandom(1024 * 100))
f.close()

# upload the file
url = "http://localhost:7071/v1/Remoting/UploadDirectory?hostName={0}".format(machines[0]['hostName'])
fileinfo = {"sourceDir": sourceDestDir, "destinationDir": sourceDestDir}
status_response = urllib.urlopen(url, data=json.dumps(fileinfo))

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

print "-----Upload Directory Results-----"
# check the exit code
if not result:
    print "Upload was not successful"
else:
    print "Upload was successful"
print "\n"


# ------------------- POST /Remoting/DownloadDirectory -------------------
#
# Params: hostName(Required)
# data(json)(Required)
#
# returns a JSON encapsulated boolean
#
# data { sourceDir = "C:\\tmp\\stuff", destinationDir = "C:\\tmp\\stuff123" }
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# generate a file to use, we will use this file location for source and destination
sourceNewDestDir = "C:\\tmp\\stuff123"

# upload the file
url = "http://localhost:7071/v1/Remoting/UploadDirectory?hostName={0}".format(machines[0]['hostName'])
fileinfo = {"sourceDir": sourceDestDir, "destinationDir": sourceNewDestDir}
status_response = urllib.urlopen(url, data=json.dumps(fileinfo))

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

print "-----Download Directory Results-----"
# check the exit code
if not result:
    print "Download was not successful"
else:
    print "Download was successful"
print "\n"

import urllib
import json


# ------------------- POST /PodDeployment/CreateSnapShot -------------------
#
# Params: name(Required)
# data(json)(Optional)
#
# returns a JSON encapsulated boolean
#
# data: { "machines": [ "myhost1", "myhost2" ] }
#
url = "http://localhost:7071/v1/PodDeployment/CreateSnapShot?name=MYSNAPSHOT"
status_response = urllib.urlopen(url, "")
# load the json string into an object
result = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the result
if result:
    print "-----Successfully created snap shot-----"
else:
    print "-----Failed to create snap shot. See AASDK Logs.-----"
print "\r\n"


# ------------------- POST /PodDeployment/RevertToSnapShot -------------------
#
# Params: name(Required)
# data(json)(Optional)
#
# returns a JSON encapsulated boolean
#
# data: { "machines": [ "myhost1", "myhost2" ] }
#
url = "http://localhost:7071/v1/PodDeployment/RevertToSnapShot?name=MYSNAPSHOT"
status_response = urllib.urlopen(url, "")
# load the json string into an object
result = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the result
if result:
    print "-----Successfully reverted to snap shot-----"
else:
    print "-----Failed to revert to snap shot. See AASDK Logs.-----"
print "\r\n"


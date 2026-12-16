import urllib
import json


# ------------------- GET /PodInfo/GetMachines -------------------
#
# Params: roleType(Optional), osType(Optional) - See Examples below
#
# returns a list of MachineInfo objects with format:
#
# { "rootUsername": "root", "password": "pass", "poweredOn": true, "osType": "WINDOWS", "ipAddress": "10.10.1.1",
# "fqdn": "123ABCCTRL.bea-intopp.lab", "hostName": "123ABCCTRL", "bootOrder": 1, "domain": "bea-intopp.lab",
# "username": "mis", "role": "CONTROLLER", "rootPassword": "12345" }
#
url = "http://localhost:7071/v1/PodInfo/GetMachines"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----All machines-----"
for m in machines:
    print m.get('hostName')
print "\r\n"


# ------------------- GET /PodInfo/GetMachines -------------------
# ------------------- Filter on roleType -------------------
#
# AGENTHANDLER,BPSPBC,CASSANDRA,CLIENT,CONTROLLER,DATABASE,DXLBROKER,EPO,
# MARSERVER,MWG,TIESERVER,UNKNOWN
#
url = "http://localhost:7071/v1/PodInfo/GetMachines?roleType=EPO"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----roleTpye=EPO machines-----"
for m in machines:
    print m.get('hostName')
print "\r\n"


# ------------------- GET /PodInfo/GetMachines -------------------
# ------------------- Filter on osType -------------------
#
# Windows, Linux, MAC
#
url = "http://localhost:7071/v1/PodInfo/GetMachines?osType=Linux"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the machines returned from the call
print "-----osTpye=Linux machines-----"
for m in machines:
    print m.get('hostName')
print "\r\n"


# ------------------- GET /PodInfo/GetClients -------------------
#
# returns all clients as a list of MachineInfo objects with format:
#
# { "rootUsername": "root", "password": "pass", "poweredOn": true, "osType": "WINDOWS", "ipAddress": "10.10.1.1",
# "fqdn": "123ABCCTRL.bea-intopp.lab", "hostName": "123ABCCTRL", "bootOrder": 1, "domain": "bea-intopp.lab",
# "username": "mis", "role": "CONTROLLER", "rootPassword": "12345" }
#
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the client machines returned from the call
print "-----All clients-----"
for m in machines:
    print m.get('hostName')
print "\r\n"


# ------------------- GET /PodInfo/GetServers -------------------
#
# returns all servers as a list of MachineInfo objects with format:
#
# { "rootUsername": "root", "password": "pass", "poweredOn": true, "osType": "WINDOWS", "ipAddress": "10.10.1.1",
# "fqdn": "123ABCCTRL.bea-intopp.lab", "hostName": "123ABCCTRL", "bootOrder": 1, "domain": "bea-intopp.lab",
# "username": "mis", "role": "CONTROLLER", "rootPassword": "12345" }
#
url = "http://localhost:7071/v1/PodInfo/GetServers"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the server machines returned from the call
print "-----All servers-----"
for m in machines:
    print m.get('hostName')
print "\r\n"


# ------------------- GET /PodInfo/GetCredentials -------------------
#
# Params: credentialType(Required)
#
# returns a Credential object with format:
#
# { domain: "", hostname: "", username: "", password: "", rootUsername: "", rootPassword: "" }
#
# cred's BPS,CLOUDBRIDGE,CORPZONE,DATABASE,DOMAIN,DXL,EMAIL,GLOBALDIRECTOR,INTEL,LINUX,MAC,MAR,MFS,MWG,NAI,TIE,VSPHERE
#
url = "http://localhost:7071/v1/PodInfo/GetCredentials?credentialType=DOMAIN"
status_response = urllib.urlopen(url)
# load the json string into an object
creds = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# access the credentials returned from the call
print "-----credentials-----"
print creds.get('domain')
print creds.get('username')
print creds.get('password')
print "\r\n"


# ------------------- GET /PodInfo/GetPodConfig -------------------
#
# returns massive json blob with the entire pod config, this is not guaranteed to be the same format between release
# so use at your own risk. If there is specific POD information that is needed request an API for retrieving it
# from the CDA/AASDK team.
#
url = "http://localhost:7071/v1/PodInfo/GetPodConfig"
status_response = urllib.urlopen(url)
# load the json string into an object
config = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# print a few things from the config, 1000's of lines of json so we won't print the whole thing
print "-----POD Config-----"
print config.get('podNumber')  # number of the POD
print config.get('ExecuteCommand')  # test wrapper to run if this is not a lease
print "\r\n"

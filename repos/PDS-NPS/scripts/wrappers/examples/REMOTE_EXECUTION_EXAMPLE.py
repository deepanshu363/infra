import urllib
import json


# ------------------- POST /Remoting/Execute -------------------
#
# Params: hostName(Required), prependCommand(Optional), timeout(Optional)
# data(json)(Required)
#
# prependCommand will add the cmd /c to windows commands. This will be false by default.
# timeout is in seconds. Default is 60 seconds.
#
# returns a JSON encapsulated AResult
#
# data: { "command": "hostname" }
#
# {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# execute a command
url = "http://localhost:7071/v1/Remoting/Execute?hostName={0}&prependCmd=true".format(machines[0]['hostName'])
command = '{"command": "hostname"}'
status_response = urllib.urlopen(url, data=command)

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

print "-----Execute Results-----"
# check the exit code
if not result.get('exitCode') == 0:
    print "Command was not successful"
else:
    print "Command was successful"

# print the result
print result.get('stdOut')
print result.get('exitCode')
print "\r\n"


# ------------------- POST /Remoting/ExecuteAsync -------------------
#
# Params: hostName(Required), prependCommand(Optional), timeout(Optinal)
# data(json)(Required)
#
# prependCommand will add the cmd /c to windows commands. This will be false by default.
# timeout is in seconds. Default is 60 seconds.
#
# returns a JSON encapsulated AResult
#
# data: { "command": "ping 127.0.0.1 -n 6" }
#
# {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
#
# ------------------- GET /Remoting/WaitForExecuteStatus -------------------
#
# Params: hostName(Required), startTime(Required), PID(Required), timeout(Required)
#
# returns a JSON encapsulated AResult
#
# {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
#
# ------------------- GET /Remoting/GetExecuteStatus -------------------
#
# Params: hostName(Required), startTime(Required), PID(Required)
#
# returns a JSON encapsulated AResult
#
# {'outputFile': '', 'stdErr': '', '' '', 'PID': 1, 'resultType': 'SUCCESS', 'finished': False, 'result': '', 'startTime': 1, 'message': '', 'httpStatusCode': 200, 'exitCode': 0}
#

# get a machine to execute against
url = "http://localhost:7071/v1/PodInfo/GetClients"
status_response = urllib.urlopen(url)
# load the json string into an object
machines = json.loads(status_response.read())

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# execute a command async
url = "http://localhost:7071/v1/Remoting/ExecuteAsync?hostName={0}&prependCmd=true".format(machines[0]['hostName'])
command = '{"command": "ping 127.0.0.1 -n 6"}'
status_response = urllib.urlopen(url, data=command)

# make sure the response code was good
if status_response.getcode() is not 200:
    print "something didn't work"

# get the result
result = json.loads(status_response.read())

# store the PID and start time
PID = result.get('PID')
startTime = result.get('startTime')

# wait for the command to finish with /Remoting/WaitForExecuteStatus
# you just need the hostName, PID and startTime for each thing that you execute
# you can kick off a bunch of commands and then wait for them to complete
url = "http://localhost:7071/v1/Remoting/WaitForExecuteStatus?hostName={0}&PID={1}&startTime={2}&timeout=15".format(machines[0]['hostName'], PID, startTime)
wait_status_response = urllib.urlopen(url)

result = json.loads(wait_status_response.read())

print "-----WaitForExecuteStatus Results-----"
# check the exit code
if not result.get('exitCode') == 0:
    print "Command was not successful"
else:
    print "Command was successful"

# print the result
print result.get('stdOut')
print result.get('exitCode')

# get the results at any time with /Remoting/GetExecuteStatus
# you can get intermediate results while it is still running as well
url = "http://localhost:7071/v1/Remoting/GetExecuteStatus?hostName={0}&PID={1}&startTime={2}".format(machines[0]['hostName'], PID, startTime)
wait_status_response = urllib.urlopen(url)

result = json.loads(wait_status_response.read())

print "-----GetExecuteStatus Results-----"
# check the exit code
if not result.get('exitCode') == 0:
    print "Command was not successful"
else:
    print "Command was successful"

# print the result
print result.get('stdOut')
print result.get('exitCode')



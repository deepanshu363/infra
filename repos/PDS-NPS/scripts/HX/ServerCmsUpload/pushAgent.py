import os
import sys
import time
import json
import argparse
import selenium
import seleniumrequests

#Get rid of insecure request warnings
import requests
requests.packages.urllib3.disable_warnings() 

#parse our args
#example:  -s 10.26.23.106:3000 -u admin -p !Trellix -o linux -v 36.28.0 -f c:/Automation/Artifacts/HXAgent/IMAGE_HX_AGENT_LINUX_dev-36.28.0.cms
class VerboseParser(argparse.ArgumentParser):
    def error(self, message):
        sys.stderr.write('error: %s\n' % message)
        self.print_help()
        sys.exit(1)
        
parser=VerboseParser(description="POST an xAgent CMS file to the HXSERVER specified")
parser.add_argument("-s", "--server", help="HXServer ip or fqdn, with port if appropriate", type=str, required=True)
parser.add_argument("-u", "--user", help="HXServer user to login with", type=str, required=True)
parser.add_argument("-p", "--password", help="HXServer password to login with", type=str, required=True)
parser.add_argument("-o", "--os", help="OS for the agent CMS file, must be one of win/osx/linux", type=str, required=False)
parser.add_argument("-v", "--version", help="Agent version string", type=str, required=False)
parser.add_argument("-f", "--file", help="Full filespec of cms file to upload, using / path separator", type=str, required=True)

args=parser.parse_args()
server=args.server
username=args.user
password=args.password
agentOS=args.os
agentVer=args.version
agentFilespec=args.file

print(f"INFO:  Uploading {agentFilespec} to {server} using {username}")
if agentOS is not None:
    print(f"INFO:  CMS is targeting OS {agentOS}")
if agentVer is not None:
    print(f"INFO:  CMS is targeting agent ver {agentVer}")

exitCode=0 #if 0, we'll exit with success code.  If 1, we'll exit with failure code

try:
    #open the selenium browser instance and make the driver object ignore ssl certs
    options = selenium.webdriver.ChromeOptions()
    options.add_argument("--ignore-ssl-errors=yes")
    options.add_argument("--ignore-certificate-errors")
    driver=seleniumrequests.Chrome(options=options)

    #Login to the server
    serverURL=f"https://{server}"

    driver.get(serverURL+"/login/login")
    driver.find_element(selenium.webdriver.common.by.By.ID, "username").send_keys(username)
    driver.find_element(selenium.webdriver.common.by.By.ID, "password").send_keys(password)
    driver.find_element(selenium.webdriver.common.by.By.ID, "password").send_keys(selenium.webdriver.common.keys.Keys.ENTER)
    #Note that we don't need to verify login since the next GET will fail as Forbidden (403) if login was not a success

    #Get the versions already on the server and determine if we need to upload the agent cms
    agentVersionResponse=driver.request("GET", serverURL+"/hx/ui/v1/upgrade_versions", verify=False)
    if agentVersionResponse.status_code!=200:
        print(f"ERROR: GET of upgrade_versions failed with status code {agentVersionResponse.status_code}")
        exitCode=1
    else:
        agentVersions=json.loads(agentVersionResponse.content)
        #print(json.dumps(agentVersions, indent=4))
        alreadyUploaded=False

        #if os and ver are specified, see if version is already available for given os (win, linux, osx)
        if agentVer is not None and agentOS is not None:
            for ver in agentVersions:
                if ver["version"].find(agentVer)!=-1 and ver["platform"].find(agentOS)!=-1:
                    alreadyUploaded=True
                    print(f"INFO:  Agent version {agentVer} already loaded for platform {agentOS}.  Skipping POST of agent CMS")

        if not alreadyUploaded:
            #Not already uploaded to this server, or we don't care, so get the CSRF token and use it to POST the agent CMS file
            sessionResponse = driver.request("GET", serverURL+"/hx/ui/v1/session?type=all", verify=False)
            if sessionResponse.status_code!=200:
                print(f"ERROR: GET of session failed with status code {sessionResponse.status_code}")
                exitCode=1
            else:
                sessionInfo = json.loads(sessionResponse.content)
                if "_csrf" not in sessionInfo:
                    print(f"ERROR: GET of session?type=all did not return a csrf token")
                    exitCode=1
                else:
                    files={"upload": (os.path.basename(agentFilespec), open(agentFilespec, "rb"), "application/octet-stream", {'Expires': '0'})}
                    postResponse = driver.request("POST", serverURL+"/hx/ui/v1/upgrade_versions", data={'_csrf':sessionInfo["_csrf"]}, files=files, verify=False)
                    print(postResponse)
                    if postResponse.status_code!=200 and postResponse.status_code!=201:
                        print(f"ERROR: POST of {agentFilespec} returned status code {postResponse.status_code}")
                        exitCode=1
                    else:
                        agentPostInfo = json.loads(postResponse.content)
                        print(json.dumps(agentPostInfo, indent=4))
                        print(f"INFO: POST of {agentFilespec} to {serverURL}/hx/ui/v1/upgrade_versions was SUCCESSFUL")
                    

except ex:
    print(f"ERROR:  Exception while uploading the agent:\n {ex}")
    print(ex)
    exitCode=1
finally:    
    try:
        #shut down selenium and ensure we don't have a browser window or selenium drier still around.
        #The sleeps, below allow all active sockets to close (yes, it's a hack but it's fairly well documented to clean up stdout)
        time.sleep(5)
        driver.close()
        time.sleep(5)
        driver.quit()  #make sure the driver is gone.  May do nothing if only one browser window was open.
    except ex:
        pass  #we don't care as there is nothing we can do about it.

sys.exit(exitCode)


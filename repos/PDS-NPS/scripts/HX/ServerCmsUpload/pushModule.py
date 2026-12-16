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
#example:  -s 10.26.23.106:3000 -u admin -p !Trellix -a -f c:/Automation/Artifacts/HXModule/api-docs_1.0.0.cms
class VerboseParser(argparse.ArgumentParser):
    def error(self, message):
        sys.stderr.write('error: %s\n' % message)
        self.print_help()
        sys.exit(1)
        
parser=VerboseParser(description="POST an HX module CMS file to the HXSERVER specified")
parser.add_argument("-s", "--server", help="HXServer ip or fqdn, with port if appropriate", type=str, required=True)
parser.add_argument("-u", "--user", help="HXServer user to login with", type=str, required=True)
parser.add_argument("-p", "--password", help="HXServer password to login with", type=str, required=True)
parser.add_argument("-a", "--activate", help="Flag indicating that the module should be activated after upload", action="store_true")
parser.add_argument("-f", "--file", help="Full filespec of cms file to upload, using / path separator", type=str, required=True)

args=parser.parse_args()
server=args.server
username=args.user
password=args.password
activateToo=args.activate
moduleFilespec=args.file

print(f"INFO:  Uploading {moduleFilespec} to {server} using {username} ({'(activating)' if activateToo else '(not activating)'})")

exitCode=0 #if 0, we'll exit with success code. Error out to AASDK by setting exitCode=1 or some other number>0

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

    files={"file": (os.path.basename(moduleFilespec), open(moduleFilespec, "rb"), "application/octet-stream", {'Expires': '0'})}
    postResponse = driver.request("POST", f"{serverURL}/hx/api/services/plugin", params={"force":"true"}, files=files, verify=False)
    print(postResponse)
    if postResponse.status_code!=200 and postResponse.status_code!=201:
        print(f"ERROR: POST of {moduleFilespec} returned status code {postResponse.status_code}")
        exitCode=1
    else:
        modulePostInfo = json.loads(postResponse.content)
        print(json.dumps(modulePostInfo, indent=4))
        if "id" not in modulePostInfo:
            print(f"ERROR: POST of plugin?force=true did not return a module ID")
            exitCode=1
        else:
            print(f"INFO: POST of {moduleFilespec} to {serverURL}/hx/api/services/plugin?force=true was SUCCESSFUL with id {modulePostInfo['id']}")
            if activateToo:
                postResponse = driver.request("POST", f"{serverURL}/hx/api/services/plugin/{modulePostInfo['id']}/enable")
                print(postResponse)
                if postResponse.status_code!=200 and postResponse.status_code!=201:
                    print(f"ERROR: POST of /hx/api/services/plugin/{modulePostInfo["id"]}/enable returned status code {postResponse.status_code}")
                    exitCode=1
                else:
                    print(f"INFO: POST of /hx/api/services/plugin/{modulePostInfo["id"]}/enable was SUCCESSFUL")
                    

except ex:
    print(f"ERROR:  Exception while uploading and/or activating the HX module:\n {ex}")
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


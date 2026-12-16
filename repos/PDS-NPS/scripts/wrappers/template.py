import json
import pip
import urllib
from subprocess import call

def setupDependencies(aasdk):
    # Setup Dependencies on Controller and/or Client Machines
    print("Template:Setup Dependencies")

def updateConfig(aasdk):
    # Edit Configuration Files Required for the Automation
    print("Template:Update Config")
    
def runAutomation(aasdk):
    # Execute Automation
    print("Template:Run Automation")

def finalize(aasdk):
    # Copy Logs, Post Results, Cleanup Environment, etc.
    print("Template:Finalize")

def main(argv):
    # Entry Point to the Wrapper
    print("Template:Main")
    if len(argv) != 0:
        data = json.loads(argv)
        aasdk = data['aasdkUrl']
    else:
        aasdk = "http://localhost:7071/v1"

    setupDependencies(aasdk)
    updateConfig(aasdk)
    runAutomation(aasdk)
    finalize(aasdk)
   
    # Will Have Specific Exit Codes in the Future
    return 0

if __name__ == '__main__':
    import sys
    sys.exit(main(sys.argv[1:]))

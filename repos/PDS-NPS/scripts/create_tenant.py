# This script will assign a list of SKUs to a PreProd MVision ePO Tenant
# if the tenant does not exists, it will create it and then add the SKUs.
# Usage:  python create_tenant.py -n <pod number> -u <user> -p <password>
# note user is not the tenant name:  The tenant name will be as
#      aa<pod #>0-<user>-u1@npe-test.com
# example:  aa07e0-sar20-u1@npe-test.com
# Password requirements: at least 10 characters, a lowercase letter, an uppercase letter, a number, a symbol, no parts of your username. 
# Your password cannot be any of your last 10 passwords.

import requests
import os
import sys
import logging
import argparse
import json
import time
from datetime import datetime


logging.basicConfig(level=logging.INFO)

BPS_URL = "https://bpsapis.preprod.manage.trellix.com/Trial/CreateTrial"
#BPS_HOST = "https://scsp.preprod.mvision.mcafee.com"   -  url is deprecated
IAM_HOST = "https://preprod.iam.cloud.trellix.com"
UAM_HOST = "https://preprod.uam.api.trellix.com"
iam_client_credentials = '' #IAM_CLIENT_CRED_REMOVED
bps_client_credentials = '' #BPS_CLIENT_CRED_REMOVED

VERIFY_SSL = False
emailDomain = "npe-test.com"

global PARTITION
global TENANT
global PASSWORD 


PRODUCT_SKUS = \
    {'MSP-MVTRIAL-AA': 'Trial SKU',
     'MSP-MEDR-AA': 'EDR SKU'
   }
#PRODUCT_SKUS_STRING = '"MSP-MVTRIAL-AA"'

def skus_help():
    description = "list of SKUs to set, by default all of them.\n"
    for sku in PRODUCT_SKUS:
        description = description + "SKU '" + sku + "' includes the services: " + PRODUCT_SKUS[sku] + '\n'
    return description


def get_access_token_bps():
    logging.info("Get dynamic access token for the IAM tenant creation")
    token = None
    headers = {
        'Content-Type': 'application/x-www-form-urlencoded',
        'Authorization' : 'Basic {}'.format(bps_client_credentials)
    }

    payload='grant_type=client_credentials&scope=bps.tnt.c'
    resp = requests.post(IAM_HOST + "/iam/v1.0/token", headers=headers,data=payload)
    #,verify=VERIFY_SSL)
    logging.info( 'Response code: ' + str(resp.status_code))
    logging.info( 'Response content: ' + str(resp.content))
    if (resp.status_code == 200):
        ret = json.loads(resp.content)
        token = ret['access_token']
    else:
        logging.info("ERROR getting the dynamic access token")
    return token


def assign_sku_to_tenant(bps_token, id, sku_list, index=1):
    #url="{0}/mcafee.saas.supportportal/InternalApi/CreateOrder".format(BPS_HOST)
    url=BPS_URL
    headers = {
        'Content-Type': 'application/json',
        'Authorization' : 'Bearer {}'.format(bps_token)
    }
    user = "{0}-{1}-u{2}".format(PARTITION, id, index)

    global TENANT
    TENANT = "{0}@{1}".format(user, emailDomain)

    cnt = 1
    if sku_list:
        for sku in sku_list:
            if cnt == 1:
                PRODUCT_SKUS_STRING = "'" + sku + "'"
                cnt += 1
            else:
                PRODUCT_SKUS_STRING = PRODUCT_SKUS_STRING + "," + "'" + sku + "'"
    payload='{"FirstName": "' + user + '","LastName": "' + user + '","CompanyName": "' + user + '","Email": "' + TENANT + '","CountryCode": "US","PartitionId": "' + PARTITION + '","ProductSkus":  [' + PRODUCT_SKUS_STRING + '],"CultureCode": "en-US","OrderSource": "TrialSignup" }'
    #payload="{'FirstName': 'aa9mn0-sar36-u1', 'LastName': 'aa9mn0-sar36-u1', 'CompanyName': 'aa9mn0-sar36-u1', 'Email': 'aa9mn0-sar36-u1@npe-test.com', 'CountryCode': 'US', 'PartitionId': 'aa9mn0', 'ProductSkus': ['MSP-MVTRIAL-AA'], 'CultureCode': 'en-US', 'OrderSource': 'TrialSignup'}"
    response = requests.post(url,headers=headers, data=payload)
    logging.info('response: {}'.format(response.json()))
    logging.debug('Payload to send: ' + payload)
    logging.info("Tenant: {0} - SKU list {1}".format(TENANT, PRODUCT_SKUS_STRING))
    return None


def get_access_token_iam():
    logging.info("\n ===================== Get access token for IAM activation of tenant ====================")
    token = None
    headers = {
        'Content-Type': 'application/x-www-form-urlencoded',
        'Authorization' : 'Basic {}'.format(iam_client_credentials)
    }

    payload='grant_type=client_credentials&scope=automation%3Auser%3Aactivate'
    resp = requests.post(IAM_HOST + "/iam/v1.0/token", headers=headers,data=payload,verify=VERIFY_SSL)
    logging.info( '\n ================= Response code: ====================' + str(resp.status_code))
    logging.info( '\n ==================== Response content: ====================' + str(resp.content))
    if (resp.status_code == 200):
        ret = json.loads(resp.content)
        token = ret['access_token']
        logging.info("\n =================Retrieving access token was successful !!!!!!!! ")
    else:
        logging.info("ERROR getting the access token")
    return token
 

def post_req_iam(token):
    logging.info("POST Request being sent in order to activate the tenant")
    headers = {
        'Accept':'application/json',
        'Content-Type': 'application/json',
        'Authorization': 'Bearer {}'.format(token)
    }

    payload="{\n    \"password\": {\n    \"value\": \"" + PASSWORD + "\"\n    }\n}"
    resp = requests.post(UAM_HOST + "/preprod/api/v1/users/{}/activate".format(TENANT), data=payload, headers=headers, verify=VERIFY_SSL)
    logging.info( '\n ================= Response code: ================= ' + str(resp.status_code))
    logging.info( '\n ================= Response content: =================' + str(resp.content))
    if (resp.status_code == 200):
        ret = json.loads(resp.content)
        logging.info("\n ================= Tenant activation is successful !!!!!!!! ")
        return "pass"
    else:
        logging.info("\n ================= ERROR while acivating API")
        return "fail"



def parse_args():
    parser=argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.ArgumentDefaultsHelpFormatter
    )

    # Mandatory
    parser.add_argument(
        "--podNum",
        "-n",
        required=True,
        help="MVision ePO Pod Number",
    )

    parser.add_argument(
        "--unique_id",
        "-u",
        required=True,
        help="Unique MVision Tenant Identifier. The final tenant_user will include this identifier. "
             "i.e by using user 'xyz', the user will be '<partition>-xyz-uN'."
    )
    parser.add_argument(
        "--password",
        "-p",
        required=True,
        help="Tenant password. Password requirements: at least 10 characters, a lowercase letter, an "
              "uppercase letter, a number, a symbol, no parts of your username"
    )


    ## Optional
    parser.add_argument(
        "--quantity",
        "-q",
        default=1,
        type=int,
        help="Generate q new tenants",
    )

    parser.add_argument("--use_proxy", default=False, action='store_true',
                        help="Set this flag for using McAfee Proxy")

    parser.add_argument('--sku_list',
                        nargs='+',
                        action='store',
                        help=skus_help(),
                        default=['MSP-MVTRIAL-AA','MSP-MEDR-AA']
                        )

    args = parser.parse_args()
    logging.info("Automatic tenant onboarding with arguments: " + str(args))
    return args


def main(args):
    bps_token = get_access_token_bps()

    if args.use_proxy:
        os.environ['http_proxy'] = 'http://proxy.ess.gslb.entsec.com:9090'
        os.environ['https_proxy'] = 'http://proxy.ess.gslb.entsec.com:9090'

    global PARTITION
    PARTITION = "aa{0}0".format(args.podNum)
    logging.debug("Using partition:" + PARTITION)

    global PASSWORD
    PASSWORD = args.password
    assign_sku_to_tenant(bps_token, args.unique_id, args.sku_list)

    logging.info("sleeping 90 seconds before attempting to activate the new tenant")
    time.sleep(90) 
    iam_token = get_access_token_iam()
    if iam_token == None:
        logging.error("did not get an IAM token so we cannot continue")
        sys.exit()
        
    maxAttempts = 60
    attempts = 1
    now = datetime.now()
    current_time = now.strftime("%H:%M:%S")
    logging.info("Current Time ={0} --- attempt {1}".format(current_time, attempts))
    
    res = post_req_iam(iam_token)
    if res == "fail":
        logging.info("sleeping 2 minutes before attempting the activation again")
        time.sleep(120)
    
    while res == "fail" and attempts < maxAttempts:
        now = datetime.now()
        current_time = now.strftime("%H:%M:%S")
        logging.info("Current Time ={0} --- attempt {1}".format(current_time, attempts))
        res = post_req_iam(iam_token)
        if res == "fail":
            attempts = attempts + 1
            logging.info("sleeping 2 minutes before attempting the activation again")
            time.sleep(120)
            remain = attempts % 5
            if remain == 0:
                # after time are token expires and we need to regenerate another one
                iam_token = get_access_token_iam()

    if res == "fail":
        logging.info("\nfailed to activate tenant {0}".format(TENANT))
    else:
        logging.info("tenant {0} activated with password {1}".format(TENANT, PASSWORD))

if __name__ == "__main__":
    main(parse_args())

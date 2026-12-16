import sys
import json
import urllib3
urllib3.disable_warnings(urllib3.exceptions.InsecureRequestWarning)
import socket
import requests
import re

proxies = { "http": None, "https": None }

if __name__ == "__main__":

    params = {"proxy": None, "fqdn": None, "ip": None }
    lastparam=None
    if len(sys.argv)>1:
        for arg in sys.argv[1:]:
            if arg.startswith("--") and len(arg)>2:
                lastparam=arg[2:].lower()
            elif lastparam is not None:
                params[lastparam]=arg
                print("HXServerPolicies "+lastparam+" Argument:  " + arg)
                lastparam=None
            else:
                print("HXServerPolicies argument "+arg+" is unlabled")
                lastparam=None
    else:
        print("HXServerPolicies usage: python hxserverpolicies.py (--proxy <proxyname>) (--fqdn <hxserver fqdn>) (--ip <ipaddr>)")
        print("    If --proxy is omitted, proxy is None.  Omit if within cleanlab")
        print("    If --fqdn is omitted, it is derived from controller domain and <podnum>HXSERVER machine name")
        print("    If --ip is omitted, it is resolved via DNS from the fqdn value")
        print("    For AD enabled pods, you MUST specify both fqdn and ip")


    proxies['http']=params['proxy']

    hx_fqdn=params['fqdn']
    if hx_fqdn is None:
        fqdn=socket.getfqdn()
        print('FQDN for this machine:  '+fqdn)
        fqdnparts = fqdn.split('.',1)
        if len(fqdnparts) == 2:
            hx_fqdn = fqdnparts[0][:3]+'HXSERVER.'+fqdnparts[1]
            print('Host HXServer FQDN is:  '+hx_fqdn)
        else:
            print('Error determining FQDN for HXServer')

    host=params['ip']
    if host is None and hx_fqdn is not None:
        host = socket.gethostbyname(hx_fqdn)
        print('Host HXServer IP resolved from '+hx_fqdn+':  '+host)


    if host is not None:
        url = "https://{host}:{port}".format(host=host, port=3000)

        payload = ""
        headers = {
            'Authorization': "Basic YXBpX2FkbWluOiFUcmVsbGl4" #api_admin:!Trellix
        }
        api_url = url+'/hx/api/v3/token'
        token_response = requests.request('GET', api_url, data=payload, verify=False, headers=headers, proxies=proxies)
        if not token_response.status_code == 204:
            msg = "{0} - {1}".format(token_response.status_code, token_response.text)
            raise Exception(msg)

        #token_text  = token_response.text
        #print("token text:")
        #print(token_text)

        token_headers=token_response.headers
        #print("token headers:")
        #for hi in token_headers:
        #    print(hi+":  "+token_headers[hi])

        api_token=None
        if "X-FeApi-Token" in token_headers:
            api_token = token_headers['X-FeApi-Token']
        else:
            msg ="API token could not be located.  Server policies will not be set."
            print(msg)
            raise Exception(msg)

        hx_version=None
        if api_token is not None:
            api_url = url+'/hx/api/v3/version'
            headers = {
                'X-FEAPI-TOKEN': api_token
            }
            response = requests.request("GET", api_url, data=payload, verify=False, headers=headers, proxies=proxies)
            res = response.text
            if not response.status_code == 200:
                msg = "{0} - {1}".format(response.status_code, response.text)
                print(msg)
                raise Exception(msg)

            hx_version = float(re.compile('msoVersion.+?(\\d+.+?)"').findall(res)[0][:3])  #bdeleeuw fixed bad escape with additional backslash in string literal
            print("HX Server version:  "+str(hx_version))

        policies=None
        if hx_version is not None:
            api_url = url+'/hx/api/v3/policies'
            headers = {
                'X-FEAPI-TOKEN': api_token
            }
            response = requests.request("GET", api_url, data=payload, verify=False, headers=headers, proxies=proxies)
            escaped_response = response.content.decode('utf-8')  #.replace('\\', '\\\\')

            try:
                policies = json.loads(escaped_response)
            except ValueError:
                msg = "policies response was not valid JSON. {content}".format(content=response.content)
                print(msg)
                raise Exception(msg)

        policy = None
        if policies is not None and 'data' in policies:
          if policies['data'] is not None and 'entries' in policies['data']:
            for obj in policies['data']['entries']:
               if obj is not None and 'name' in obj:
                   if obj['name'] is not None and obj['name'].lower()=='agent default policy':
                       policy=obj

        updated_policy=None
        default_agent_policy_id=None
        if policy is None:
            msg = "Default Agent Policy was not found.  Can not update a non-existant default policy."
            print(msg)
            raise Exception(msg)
        else:
            #print('-----------------ORIGINAL AGENT DEFAULT POLICY-----------------------')
            #print(json.dumps(policy))

            if '_id' in policy and policy['_id'] is not None:
                default_agent_policy_id = policy['_id']
                del policy['_id']
                if 'categories' in policy and policy['categories'] is not None:
                    if 'server_address' not in policy['categories']:
                        policy['categories']['server_address']=None

                    if policy['categories']['server_address'] is None:
                        policy['categories']['server_address']={'servers':[]}

                    if 'servers' not in policy['categories']['server_address'] or policy['categories']['server_address']['servers'] is None:
                        policy['categories']['server_address']['servers']=[]

                    server_present=False
                    for server in policy['categories']['server_address']['servers']:
                        if server['hostname'].lower()!=hx_fqdn.lower():
                            server["provisioning"]={"enable":False, "legacy_primary":False} #Make sure other ones are not primary or even enabled
                        else:
                            server_present=True  #Nothing to do since the HX Server is already in the list.  Leave it alone

                    if not server_present:
                        policy['categories']['server_address']['servers'].append({"hostname":hx_fqdn,"provisioning":{"enable":True,"legacy_primary":True}})

                        for f in ['name', 'description', 'default', 'policy_type_id', 'priority', 'enabled', 'categories']:
                            if updated_policy is None:
                                updated_policy={}
                            updated_policy[f]=policy[f]
                    else:
                        print("Agent Default Policy is already correct")

        if updated_policy is not None:
            #print('-----------------AGENT DEFAULT POLICY UPDATE-----------------------')
            #print(json.dumps(updated_policy))
            api_url = url+'/hx/api/v3/policies/'+default_agent_policy_id
            headers = {
                'Content-Type': 'application/json',
                'X-FEAPI-TOKEN': api_token
            }

            response = requests.request("PUT", api_url, data=json.dumps(updated_policy), verify=False, headers=headers, proxies=proxies)
            res = response.text
            if not response.status_code == 200:
                msg = "{0} - {1}".format(response.status_code, response.text)
                print(msg)
                raise Exception(msg)
            else:
                print("Agent Default Policy has been updated")
    else:
        msg="HX Server machine could not be found!  Be sure to include the domain and/or ip argument"
        print(msg)

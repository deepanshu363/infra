cda_environment = 'staging'  # can be None, in that case cda_eportal_url and cda_api_url will be considered.
cda_eportal_url = 'http://cdaappstage001.beaeng.mfeeng.org/Provisioning/CDAConfig'
cda_api_url = 'http://cdaappstage001.beaeng.mfeeng.org/Services/'
cda_on_cda_pod_number = ""   # Default value is Empty string
cda_on_cda_url = 'http://{}cdajmsv2.cda.bea.lab/Services/'.format(cda_on_cda_pod_number)
config_to_lease = []    # Update config list to run the test. Example : ["25321", "25322", "25323"]
create_pod_payload = {
    "Config_Id": "",
    "Execute_Inputs": {"Type": "LEASE"}
    }
interval_api_call = 1

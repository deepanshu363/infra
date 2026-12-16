cda_environment = 'staging'  # can be None, in that case cda_eportal_url and cda_api_url will be considered.
cda_eportal_url = 'http://cdaappstage001.beaeng.mfeeng.org/Provisioning/CDAConfig'
cda_api_url = 'http://cdaappstage001.beaeng.mfeeng.org/Services/'
cda_prod_db_server = 'cdasqlprod001.beaeng.mfeeng.org'
dbName = "CDA"
exclude_deleted_configs = True
exclude_mvision_pod_type = True
cda_soak_config_id = 8903

#Splunk Variables
splunk_token = "f792c2db-b841-4a7a-9c05-31e94d9655c4"
splunk_server = "https://ede-splsearch01.ede.bea.lab"  # Eg: "https://ede-splsearch01.ede.bea.lab"
splunk_port = 8088

create_pod_payload = {
                "Config_Id": "",
                "Modify_Inputs": {"Test_Suite_Change": {"EMPTY_TEST.py": "Add"}},
                "Execute_Inputs": {"Type": "AUTOMATION", "Test_Name": "EMPTY_TEST.py"}
            }
#Macros
test_date = "Test_Date"
ConfigName = "Config_Name"
ConfigIDKey = "Config_ID"
prod_jmsID = "Prod_jmsID"
prod_job_created_time = "Prod_Job_Created"
prod_job_state = "Prod_Job_State"
prod_error = "Prod_Error"
stage_job_id = "Stage_JobGuid"
stage_job_state = "Stage_Job_State"
stage_error = "Stage_Error"

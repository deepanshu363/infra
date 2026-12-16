__copyright__ = "Copyright 2020, McAfee"
__author__ = "shravan_bommu@mcafee.com"

import os
from behave import given, when, then
from lib.cda.api.services import CdaApi
from test.cda_portal_cred import CdaPortalCred
from utils.json_operation import JsonOperation
from utils.logger import Log

dir_path = os.path.dirname(os.path.realpath(__file__))

@given('the http connection is ready for the CDA')
def given_step_impl(context):
    username, password = CdaPortalCred.get_cred()
    context.cdaApiObj = CdaApi(username, password)


@when('the user requested to automation of {config_id} and "{test_name}"')
def when_step_impl(context, config_id, test_name):
    context.config_id, context.test_name = config_id, test_name
    update_request_data(context)
    create_pod_json = dir_path + '\\create_pod_request.json'
    resp = context.cdaApiObj.create_pod(create_pod_json)
    context.resp = JsonOperation.get_json(resp.get('response'))


@then('the job created for the user')
def then_step_impl(context):
    if context.resp.get('Status') == "Ok":
        content = context.resp.get('Content')
        Log.info(" JobGuid : " + str(content.get('JobGuid')))
        Log.info(" Config_Id : " + str(content.get('Config_Id')))
        Log.info(" Config_Name : " + str(content.get('Config_Name')))
    assert context.resp.get('Status') == "Ok"


def update_request_data(context):
    file_path = dir_path + '\\create_pod_request.json'
    json_file = open(file_path, "r")
    data = JsonOperation.get_json(json_file)
    print(data)
    json_file.close()

    ## Working with buffered content
    data["Config_Id"] = context.config_id
    data["Execute_Inputs"]["Test_Name"] = context.test_name

    ## Save our changes to JSON file
    json_file = open(file_path, "w+")
    JsonOperation.put_json(json_file, data)
    json_file.close()

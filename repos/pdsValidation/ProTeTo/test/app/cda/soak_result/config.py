pdsval_proteto_testing_channel = "https://trellix365.webhook.office.com/webhookb2/76d6a789-065e-4f5b-b7c4-2c182721b2e6" \
                          "@79a1372c-d71b-4c8f-a8fe-41ecd14a82b7/IncomingWebhook/feee273ba497439aab65fb7c4199b934" \
                          "/3168c8af-d0f1-45be-a5eb-627c7161c800"

interoperability_staging_channel = "https://trellix365.webhook.office.com/webhookb2/2b6411a8-7220-4092-b7f4-3177b4d087d2" \
                          "@79a1372c-d71b-4c8f-a8fe-41ecd14a82b7/IncomingWebhook/a44cf9d187564114bfa82bbfaa3ac680" \
                          "/da35f815-ab26-4cf6-b71a-c7e49d07eeb1"
soak_result_xls = '\soak_result.xlsx'
soak_shared_drive = '//lvscdalib1/Automation/SoakLogFiles/'
result_post_format = (("\\n", "<br>"), ('<tr>', '<tr style = "background-color: White; color: black">'),
                 ('<td>Config ID', '<td><b> Config ID </b>'),
                 ('<td>Error', '<td><b> Error </b>'),
                 ('<td>POD Number', '<td><b> POD Number </b>'),
                 ('<td>Pass Percentage', '<td nowrap="nowrap" bgcolor="yellow"><b> Pass Percentage </b>'),
                 ('<br>Number of Passed Configs', '<br><b> Number of Passed Configs </b>'),
                 ('<br>Number of Failed Configs', '<br><b> Number of Failed Configs </b>'),
                 ('<br>Total Number of Configs', '<br><b> Total Number of Configs </b>'))

soak_time = [16, 23]
half_hour = 1800
environment = 'Production'
splunk_username = 'svcacct-PDSVAL'
splunk_url = 'https://ede-splsearch01.ede.bea.lab:8000/en-GB/app/cda/cda_soak_test_results'
login_xpath = '/html/body/div[2]/div/div/div[1]/form/fieldset/input[1]'
result_table_xpath = '/html/body/div[2]/div/div[3]/div[3]/div/div/div[2]/div' \
                     '/div[2]/div/div[1]/div/div[1]/div/div/div/table/tbody'
jms_id_xpath = "/html/body/div[2]/div/div[3]/div[3]/div/div/div[2]/div/div[2]" \
               "/div/div[1]/div/div[1]/div/div/div/table/tbody/tr["
eportal_jms_id_xpath = '/html/body/nav/div/div[2]/ul[3]/li/a'
continue_button_xpath = "/html/body/div[5]/div/div/div[1]/div[3]/button[2]/span/span"

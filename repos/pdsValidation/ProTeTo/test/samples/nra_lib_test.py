from lib.cda.nra.services import NRAApi
import os
import time
os.environ['no_proxy'] = '10.26.88.35'
nra_obj = NRAApi('10.26.88.35')
res = nra_obj.nra_async_execute(request_input = 'c:\\windows\\system32\\cmd.exe /c "systeminfo | findstr /B /C:\"Domain\" /C:\"Host Name:\""')
print(res)

res = nra_obj.get_status_of_async_call(pid = str(res['response']['PID']), start_time= str(res['response']['StartTime']))
print(res)
time.sleep(5)
res = nra_obj.downloading_a_file(filename=res['response']['OutputFile'])
print(res)

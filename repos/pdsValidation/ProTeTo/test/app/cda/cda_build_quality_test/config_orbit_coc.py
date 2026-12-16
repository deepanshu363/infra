import os

from utils.database import DataBase
from test.app.cda.cda_build_quality_test.coc_orbit import sql_query
from test.app.cda.cda_build_quality_test.coc_db_creds import get_coc_db_rw_and_jms_login_creds
from utils.logger import Log
from utils.power_shell_connection import PowerShellConnection 

def update_db_for_run_orbit_type_pods(pod_num):
    Log.info("Connecting via ODBC")
    db_server = "{}CDASQLV2.cda.bea.lab".format(pod_num)
    db_username, db_password = get_coc_db_rw_and_jms_login_creds.get_db_rw_creds()
    dbname = "CDA"
    cda_sql_obj = DataBase('mssql', db_server, dbname, db_username, db_password)
    Log.info("Connected!\n")
    statements = sql_query
    statements = statements.replace("'http://cdcdajmsv2.cda.bea.lab';", "'http://{}cdcdajmsv2.cda.bea.lab';".format(pod_num))
    cda_sql_obj.execute_query(statements)
    cda_sql_obj.commit()
    cda_sql_obj.close()

    # RESTART RM SERVICE
    machine = "{}CDAJMSV2".format(pod_num)
    os.environ["NO_PROXY"] = machine
    username, password = get_coc_db_rw_and_jms_login_creds.get_jms_login_creds()
    con_obj = PowerShellConnection(machine, username, password)
    con_obj.connect()
    command = 'net stop CDA-ResourceManagerService'
    output = con_obj.execute_cmd(command)
    Log.info(output)
    command = 'net start CDA-ResourceManagerService'
    output = con_obj.execute_cmd(command)
    Log.info(output)





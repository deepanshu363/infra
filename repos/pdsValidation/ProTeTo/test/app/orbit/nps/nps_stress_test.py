__copyright__ = "Copyright 2021, McAfee"
__author__ = "Munichandra_Yadam@Mcafee.com"

import os
import random
import subprocess
import shutil
import glob
from datetime import date, datetime
from time import sleep

from utils.proteto_thread import ProtetoThread
from utils.directory_utils import DirectoryUtils
from utils.logger import Log
from utils.proteto_exception import ProtetoException
from test.app.orbit.nps.config import jenkins_urls, windows_machine_labels, node_count,  \
    osx_lease_max_limit, linux_lease_max_limit, linux_machine_labels, osx_machine_labels, all_mixed, only_osx, \
    only_linux, only_win, windows_config_id, linux_config_id, osx_config_id, cda_environment_url
lease_trigger_cmd_list = []


def get_all_mixed_vm_name(max_limit):
    machine_label_list = []
    osx_leases, linux_leases = 0, 0
    while len(machine_label_list) != max_limit:
        base_vm_name = random.choice(windows_machine_labels + linux_machine_labels + osx_machine_labels)
        if "osx" in base_vm_name:
            osx_leases += 1
        elif "orbit-" in base_vm_name:
            linux_leases += 1
        if base_vm_name in windows_machine_labels:
            machine_label_list.append(base_vm_name)
        elif osx_leases > osx_lease_max_limit:
            continue
        elif linux_leases > linux_lease_max_limit:
            continue
        else:
            machine_label_list.append(base_vm_name)
    return machine_label_list


def create_thread_cmds(max_nodes):
    global lease_trigger_cmd_list
    if all_mixed:
        base_vm_name_list = get_all_mixed_vm_name(max_limit=max_nodes)
        for i in range(0, len(base_vm_name_list)):
            param = "-t Windows"
            config_id = windows_config_id
            if "osx" in base_vm_name_list[i]:
                param = "-t OSX"
                config_id = osx_config_id
            elif "-orbit-" in base_vm_name_list[i]:
                param = "-t Linux"
                config_id = linux_config_id
            instance_name = random.choice(jenkins_urls)
            product_name = instance_name.split("/")[-1]
            my_cmd = "orbit cda create-node -c {0} -m {1} -o {2} -r STAGE {3} -u {4}".format(
                config_id, base_vm_name_list[i], product_name, param, instance_name)
            lease_trigger_cmd_list.append(my_cmd)
    elif only_osx:
        for i in range(0, max_nodes):
            instance_name = random.choice(jenkins_urls)
            product_name = instance_name.split("/")[-1]
            base_vm_name = random.choice(osx_machine_labels)
            config_id = osx_config_id
            my_cmd = "orbit cda create-node -c {0} -m {1} -o {2} -r STAGE -t OSX -u {3}".format(
                config_id, base_vm_name, product_name, instance_name)
            lease_trigger_cmd_list.append(my_cmd)
    elif only_linux:
        for i in range(0, max_nodes):
            instance_name = random.choice(jenkins_urls)
            product_name = instance_name.split("/")[-1]
            base_vm_name = random.choice(linux_machine_labels)
            config_id = linux_config_id
            my_cmd = "orbit cda create-node -c {0} -m {1} -o {2} -r STAGE -t Linux -u {3}".format(
                config_id, base_vm_name, product_name, instance_name)
            lease_trigger_cmd_list.append(my_cmd)
    elif only_win:
        for i in range(0, max_nodes):
            instance_name = random.choice(jenkins_urls)
            product_name = instance_name.split("/")[-1]
            base_vm_name = random.choice(windows_machine_labels)
            config_id = windows_config_id            
            my_cmd = "orbit cda create-node -c {0} -m {1} -o {2} -r STAGE -t Windows -u {3}".format(
                config_id, base_vm_name, product_name, instance_name) 
            lease_trigger_cmd_list.append(my_cmd)


def run_log_parser():
    d_path = root_dir + "\\test\\app\\orbit\\nps\\"
    cmd = "python %s\\log_parser.py -f node_status-* -d %s" % (d_path, d_path)
    Log.info("Log parser cmd {}".format(cmd))
    subprocess.Popen(cmd, shell=True).wait()


def main():           

    create_thread_cmds(max_nodes=node_count)
    # Run stress test here
    start_time_main = str(datetime.now())
    Log.info("Test Start Time: {0}".format(start_time_main))

    execute_threaded_stress_test()

    end_time_main = str(datetime.now())
    Log.info("Test End Time: {0}".format(end_time_main))

    Log.debug("Waiting for 30 seconds before freeing up leases...")
    sleep(30)

    file_to_write = open("timestamp.txt", "w")
    file_to_write.writelines("Test Start Time : " + start_time_main + "\n")
    file_to_write = open("timestamp.txt", "a")
    file_to_write.writelines("Test End Time : " + end_time_main + "\n")
    file_to_write.close()

    # Run log parser including free lease too
    Log.step("Starting lease removal")
    run_log_parser()

    Log.step("Moving log file(s)")
    copy_log_files()


def copy_log_files():
    src_path = root_dir + "\\test\\app\\orbit\\nps\\"
    src_dir = os.path.expanduser("~") + os.path.sep + "NPS_Stress_Test"
    if not os.path.exists(src_dir):
        os.mkdir(src_dir)
    dir_name = "all_mixed"
    if only_osx:
        dir_name = "osx"
    elif only_linux:
        dir_name = "linux"
    elif only_win:
        dir_name = "windows"

    if not os.path.exists(src_dir + os.path.sep + dir_name):
        os.mkdir(src_dir + os.path.sep + dir_name)

    dest_dir = src_dir + os.path.sep + dir_name + os.path.sep + str(node_count) + "_nodes"
    if not os.path.exists(dest_dir):
        os.mkdir(dest_dir)

    Log.debug("Copying files from {0} => {1}".format(src_path, dest_dir))
    for filename in glob.glob(os.path.join(src_path, '*.log')):
        shutil.move(filename, dest_dir)
    for filename in glob.glob(os.path.join(src_path, '*.txt')):
        shutil.move(filename, dest_dir)


def execute_threaded_stress_test():
    global lease_trigger_cmd_list
    thread_list = []
    for i in range(len(lease_trigger_cmd_list)):
        Log.debug(lease_trigger_cmd_list[i])
        thread = ProtetoThread(target=execute_stress_test_cmd, name="stress_test_trigger_thread_" + str(i),
                               args=(str(lease_trigger_cmd_list[i]),))
        thread_list.append(thread)
        thread.start()
        sleep(1)
    Log.debug("Trigger Stress Test using Threads Started...")

    Log.debug("Waiting for all build triggers to be completed")
    for thread in thread_list:
        return_value = thread.join()
        if isinstance(return_value, ProtetoException):
            Log.error("Thread {0} failed with error: {1}".format(thread.getName(), return_value))


def execute_stress_test_cmd(create_lease_cmd=None):
    Log.debug("Creating Lease")
    today = date.today()
    now = datetime.now()
    timestamped_filename = "node_status-" + today.strftime("%b-%d-%Y") + "-" + now.strftime("%H-%M-%S")
    file_name = root_dir + "\\test\\app\\orbit\\nps\\" + timestamped_filename + ".txt"
    if create_lease_cmd is not None:
        start_time = str(datetime.now())
        os.system("echo Node Create Start Time: " + start_time + " > " + file_name + " 2>&1")
        os.system("echo Node Creation Command: " + create_lease_cmd + " >> " + file_name + " 2>&1")
        os.system(create_lease_cmd + " >> " + file_name + " 2>&1")
        end_time = str(datetime.now())
        os.system("echo Node Create End Time: " + end_time + " >> " + file_name + " 2>&1")


if __name__ == '__main__':
    root_dir = os.path.normpath(DirectoryUtils.get_parent_directory())
    python_path = os.getenv('PYTHONPATH')
    os.environ["PATH"] += os.pathsep + "C:\\Workspace\\Orbit\\Github_Repos\\orbit-pypeline"
    os.environ["ORBIT_PYPELINE_VERSION"] = "1.1.0.43"
    if cda_environment_url is not None:
        os.environ["CDA_TEST_URL"] = cda_environment_url
    if root_dir not in python_path:
        raise ProtetoException("PYTHONPATH is not properly set for the root directory, please verify...")
    main()

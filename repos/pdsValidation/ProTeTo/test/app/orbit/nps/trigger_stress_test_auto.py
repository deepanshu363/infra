import os
import re
import subprocess
from time import sleep
from utils.logger import Log
from utils.directory_utils import DirectoryUtils
from test.app.orbit.nps.config import nodes_count_list, only_osx, only_win, only_linux, all_mixed


def trigger_stress_test():
    Log.step("Running Stress Test(s)")
    for i in range(len(nodes_count_list)):
        file_input = open(parent_dir + os.path.sep + "config.py", "rt")
        file_output = open(parent_dir + os.path.sep + "config_upd.py", "wt")
        input_lines = file_input.readlines()
        for line in input_lines:
            line = re.sub(r'^[node_cut]+ = \d+', "node_count = {}".format(nodes_count_list[i]), line.rstrip())
            file_output.write(line)
            file_output.write("\n")

        file_input.close()
        file_output.close()
        os.remove(parent_dir + os.path.sep + "config.py")
        os.rename(parent_dir + os.path.sep + "config_upd.py", parent_dir + os.path.sep + "config.py")
        Log.info("sleeping for 5 seconds before triggering stress test for {0} node(s)".format(nodes_count_list[i]))
        sleep(5)

        stress_test_script_abs_path = parent_dir + os.path.sep + "nps_stress_test.py"
        trigger_stress_test_cmd = "python {0}".format(stress_test_script_abs_path)
        Log.info("Executing Stress Test Command {}".format(trigger_stress_test_cmd))
        p = subprocess.Popen(trigger_stress_test_cmd, shell=True).wait()


def trigger_visualization(dir_name):
    Log.step("Analysing Stress Test Result(s)")
    visualization_script_path = parent_dir + os.path.sep + "visualize.py"
    dir_path = os.path.expanduser("~") + os.path.sep + "NPS_Stress_Test" + os.path.sep + dir_name
    file_name = os.path.basename(dir_name) + ".csv"
    script_cli_params = "-d {} -c {}".format(dir_path, file_name)
    trigger_visualization_cmd = "python {0} {1}".format(visualization_script_path, script_cli_params)
    Log.info("Executing Visualization Command {}".format(trigger_visualization_cmd))
    p = subprocess.Popen(trigger_visualization_cmd, shell=True).wait()


def main():
    dir_name = "all_mixed"
    if only_osx:
        dir_name = "osx"
    elif only_linux:
        dir_name = "linux"
    elif only_win:
        dir_name = "windows"

    trigger_stress_test()
    sleep(3)
    trigger_visualization(dir_name=dir_name)


if __name__ == '__main__':
    parent_dir = os.path.normpath(DirectoryUtils.get_parent_directory(file_abs_path=__file__, levels=0))
    filter_list = [only_linux, only_win, only_osx, all_mixed]
    if filter_list.count(True) > 1 or filter_list.count(True) < 1:
        Log.error("AT LEAST ONE and ONLY ONE stress test trigger type can be true, please set either of one to True "
                  "in the config file!")
        exit(1)
    main()

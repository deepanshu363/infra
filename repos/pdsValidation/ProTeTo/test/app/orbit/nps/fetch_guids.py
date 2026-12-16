import argparse
import os
import sys
from time import sleep
from test.app.orbit.nps.config import free_lease, sleep_time


"""
This python file helps to parse the final log which has all the details of nodes creation mainly through API and 
returns the GUIDs of all the created leases.
This script will be mainly used for fetching GUIDs of created leases and removal of those leases.
It creates a log file (contains the GUIDs and IPs of all the leases) and prints the size of list (GUID list)

This script take multiple parameters like:
    1. -f / --file_name_pattern (string) (required) => Input file(s) name pattern.
    2. -o / --out_file (string) => Output file name. Defaults to jobGUIDs.log
    3. -fl / --free_leases (bool) => Set to True if want to remove all the leases with fetched GUIDs
    
How to execute this script:
    To see help options =>
        python fetch_guids.py -h [This will show the usage for this script]
    Sample execution
        python fetch_guids.py -f stress-test -d "C:\\Orbit\\NPS" -o final_output.log
        python fetch_guids.py -f stress-test -d "C:\\Orbit\\NPS" 

        Assuming that input file name is stress-test-100-nodes-1.txt, stress-test-100-nodes-1.txt .... so on
        and the directory where input file is located is: C:\\Orbit\\NPS
"""

input_file_dir = ""
out_file = ""


def get_job_guids(input_file):
    job_guid_list = []
    file_data = open(input_file)
    for each_line in file_data:
        if "JobGuid" in each_line:
            write_to_file(each_line)
            substring_to_replace = ["{", "\"JobGuid\": ", "}", "\""]
            job_guid = each_line.split(",")[0]
            line_data = replace_substrings(job_guid, substring_to_replace)
            job_guid_list.append(line_data)
    return job_guid_list


def replace_substrings(string_data, list_of_substring_to_replace):
    temp_string_data = string_data
    for i in range(len(list_of_substring_to_replace)):
        temp_string_data = temp_string_data.replace(list_of_substring_to_replace[i], "")
    return temp_string_data


def write_to_file(data):
    os.chdir(input_file_dir)
    file_to_write = open(out_file, "a+")
    file_to_write.writelines(data)
    file_to_write.close()


def validate_cli():
    parser = argparse.ArgumentParser(description='Inputs for Fetching GUIDs from consolidated log file')

    parser.add_argument("-f", "--file_path", required=True, type=str,
                        help="(string) Input file path which has all the Consolidated GUIDs.")
    parser.add_argument("-o", "--out_file", required=False, type=str,
                        help="(string) Outfile name. Defaults to jobGUIDs.log")
    parser.add_argument("-fl", "--free_leases", required=False, type=bool,
                        help="(boolean)Free all the leases which were created")
    cli_input = parser.parse_args()
    return cli_input


def main():
    dir_path = os.path.dirname(os.path.realpath(__file__))
    global input_file_dir, out_file
    cli_args = validate_cli()
    path_separator = "\\"
    if sys.platform.startswith('linux'):
        path_separator = "/"

    input_file_dir_list = cli_args.file_path.split(path_separator)
    input_file_dir = cli_args.file_path.replace(input_file_dir_list[len(input_file_dir_list) - 1], "")
    out_file = cli_args.out_file if cli_args.out_file is not None else "jobGUIDs.log"

    print("\n********************")
    print("Executing Script: fetch_guids.py")

    if os.path.exists(input_file_dir + path_separator + out_file):
        print("File: \"{0}\" exists in \"{1}\", removing the file...".format(out_file, input_file_dir))
        os.remove(input_file_dir + path_separator + out_file)

    guid_list = get_job_guids(input_file=cli_args.file_path)
    print("Total GUIDs found from the log file: \"{0}\" is {1}".format(cli_args.file_path, len(guid_list)))
    print("Fetched GUIDs is stored in the directory: \"{0}\" and file name is: \"{1}\"".format(input_file_dir,
                                                                                               out_file))
    # Free Lease if set to True from CLI or from the config file
    if cli_args.free_leases or free_lease:
        print("Freeing active leases")
        print("Sleeping for: {0} seconds before Freeing active leases".format(sleep_time))
        sleep(sleep_time)
        cmd = f"{dir_path}{path_separator}free_cda_active_leases.py -f {input_file_dir}{out_file}"
        print("Executing Command: {0}".format(cmd))
        os.system("python {0}".format(cmd))
    else:
        print("Skipping to free active leases")


if __name__ == '__main__':
    main()

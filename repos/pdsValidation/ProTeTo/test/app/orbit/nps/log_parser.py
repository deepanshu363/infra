import sys
import glob
import os
import argparse
from time import sleep
from test.app.orbit.nps.config import fetch_guids, sleep_time
from utils.logger import Log
global file_name_pattern, input_directory, output_file

"""
This python file helps to parse all the individual logs and create a master log with all the details of node creation.

This script take multiple parameters like:
    1. -f / --file_name_pattern (string) (required) => Input file(s) name pattern.
    2. -d / --directory (string) (required) => Path to directory where all the input file exists
    3. -o / --out_file (string) => Output file name. Defaults to main_log.txt
    
How to execute this script:
    To see help options =>
        python log_parser.py -h [This will show the usage for this script]
    Sample execution
        python log_parser.py -f stress-test -d "C:\\Orbit\\NPS" -o final_output.log
        python log_parser.py -f stress-test -d "C:\\Orbit\\NPS" 
        
        Assuming that input file name is stress-test-100-nodes-1.txt, stress-test-100-nodes-1.txt .... so on
        and the directory where input file is located is: C:\\Orbit\\NPS
"""


def get_log_details(data):
    data_list = data.split(" /")
    write_to_file(output_file, "a", "\n<" + "==" * 100 + ">\n")
    for iterator in data_list:
        if "-c" in iterator:
            data_to_add = "Config ID: {0}\n".format(iterator.replace("--c", ""))
            write_to_file(output_file, "a", data_to_add)
        if "-m" in iterator:
            data_to_add = "Machine Requested: {0}\n".format(iterator.replace("--m", ""))
            write_to_file(output_file, "a", data_to_add)
        if "-n" in iterator and "cda create" not in iterator:
            data_to_add = "Machine Name: {0}\n".format(iterator.replace("--n", ""))
            write_to_file(output_file, "a", data_to_add)


def get_related_details(files_list):
    for files in files_list:
        file_data = open(files)
        lines = file_data.readlines()
        for each_line in lines:
            if log_string_pattern[1] in each_line:
                line_data = each_line.replace(" -", " /--")
                get_log_details(line_data)

        for each_line in lines:
            if log_string_pattern[0] in each_line:
                write_to_file(output_file, "a", each_line)
            if log_string_pattern[1] in each_line:
                data_to_write = "Command Used: {0}".format(each_line)
                write_to_file(output_file, "a", data_to_write)
            if log_string_pattern[2] in each_line:
                write_to_file(output_file, "a", each_line)

        write_to_file(output_file, "a", "Other details ===>\n")
        for each_line in lines:
            if log_string_pattern[0] not in each_line and log_string_pattern[1] not in each_line and log_string_pattern[
                2] \
                    not in each_line and "node cmd" not in each_line and "#" not in each_line:
                write_to_file(output_file, "a", each_line)


def get_overall_details():
    write_to_file(output_file, "w", "Orbit NPS Provisioning Stats\n")
    timestamp_file = "timestamp.txt"
    if not os.path.exists(input_directory + timestamp_file):
        print("File: \"timestamp.txt\" does not exists in the directory: \"{0}\"".format(input_directory))
        print("skipping to fetch overall timestamp details...")
    else:
        timestamp_data = open(timestamp_file)
        for each_line in timestamp_data:
            write_to_file(output_file, "a", each_line)


def write_to_file(file_name, mode, data):
    file_to_write = open(file_name, mode)
    file_to_write.writelines(data)
    file_to_write.close()


def validate_cli():
    parser = argparse.ArgumentParser(description='Inputs for Log Parsing')

    parser.add_argument("-f", "--file_name_pattern", required=True, type=str,
                        help="(string) Pattern of the file name which needs to be parsed")
    parser.add_argument("-d", "--directory", required=True, type=str,
                        help="(string) Path to the directory where the input log files exists")
    parser.add_argument("-o", "--out_file", required=False, type=str,
                        help="(string) Name of the output file. Defaults to main_log.txt")
    parser.add_argument("-fl", "--free_leases", required=False, type=bool,
                        help="(boolean) Set to true if need to fetch all the GUIDs and free the leases.")
    cli_input = parser.parse_args()
    return cli_input


def parse_log_files(args):
    dir_path = os.path.dirname(os.path.realpath(__file__))
    global file_name_pattern, input_directory, output_file
    pattern_suffix = "*.txt"
    path_separator = "\\"
    if sys.platform.startswith('linux'):
        path_separator = "/"
    file_name_pattern = args.file_name_pattern
    input_directory = args.directory
    if args.out_file is not None:
        output_file = args.out_file
    else:
        output_file = "main_log.txt"

    print("\n********************")
    print("Executing Script: log_parser.py")

    print("Looking for file names with pattern: \"{0}{1}\" in directory: \"{2}\"".format(file_name_pattern,
                                                                                         pattern_suffix,
                                                                                         input_directory))
    print("Will be writing the final output to file: \"{0}\" in directory: \"{1}\"".format(output_file,
                                                                                           input_directory))

    os.chdir(input_directory)
    get_overall_details()
    list_of_files_to_be_processed = glob.glob(file_name_pattern + pattern_suffix)
    if len(list_of_files_to_be_processed) < 1:
        print("Not able to find file with provided pattern, please re-check the file pattern...!")
    else:
        get_related_details(list_of_files_to_be_processed)
    if fetch_guids or args_list.free_leases:
        print("Sleeping for: {0} seconds before fetching the GUIDs".format(sleep_time))
        sleep(sleep_time)
        cmd = f"{dir_path}{path_separator}fetch_guids.py -f {input_directory}{path_separator}{output_file} -fl " \
              f"{args_list.free_leases}"
        print("Executing Command: {0}".format(cmd))
        os.system("python {0}".format(cmd))


if __name__ == '__main__':
    log_string_pattern = ["Node create start time", "orbit cda create-node -c", "Node create end time", "Error"]
    args_list = validate_cli()
    parse_log_files(args_list)

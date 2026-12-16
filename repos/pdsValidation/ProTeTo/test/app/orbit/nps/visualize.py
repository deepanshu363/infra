import os
import argparse
import subprocess
import pandas as pd
from utils.logger import Log
from matplotlib import pyplot as plt
from utils.directory_utils import DirectoryUtils


def create_chart(csv_filename, output_filename):
    data = pd.read_csv(csv_filename)
    plt.plot(data.Nodes, data.Time_Taken_in_Minutes, 'r-o', mfc='yellow', ms='6')
    plt.legend(["Time_Taken"])
    plt.xlabel("Number of Nodes")
    plt.ylabel("Time Taken (in Minutes)")
    plt.savefig(output_filename)


def main():
    # Trigger powershell script to create CSV file
    file_filter = "timestamp.txt"
    if cli_args.filter is not None:
        file_filter = cli_args.filter
    powershell_script_path = os.path.normpath(DirectoryUtils.get_parent_directory(file_abs_path=__file__, levels=0)) + \
                             os.path.sep + "get_time_diff.ps1"
    cmd = "powershell -ExecutionPolicy ByPass -file {0} -dirPath {1} -filter {2} -csvName {3}". \
        format(powershell_script_path, cli_args.directory, file_filter, cli_args.csv_file_name)
    Log.info("Executing Command {}".format(cmd))
    subprocess.Popen(cmd, shell=True).wait()

    # Create Chart
    output_file = cli_args.csv_file_name.split(".")[0] + ".png"
    os.chdir(cli_args.directory)
    create_chart(csv_filename=cli_args.csv_file_name, output_filename=output_file)


def validate_cli():
    parser = argparse.ArgumentParser(description='Input(s) for creating chart from CSV')

    parser.add_argument("-d", "--directory", required=True, type=str,
                        help="(string) Path to the directory where the log files exists")
    parser.add_argument("-f", "--filter", required=False, type=str,
                        help="(string) Filter to find file(s) in subdirectories. Defaults to timestamp.txt")
    parser.add_argument("-c", "--csv_file_name", required=True, type=str,
                        help="(string) Output CSV file name with extension as csv")
    cli_input = parser.parse_args()
    return cli_input


if __name__ == '__main__':
    cli_args = validate_cli()
    main()

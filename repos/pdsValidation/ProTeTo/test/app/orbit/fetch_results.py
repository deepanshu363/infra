from datetime import datetime, timedelta
from lib.radar.api.services import RadarApi
from utils.logger import Log
from test.app.radar.config.get_radar_cred import RadarCred
from test.app.orbit.fetch_results_config import input_dict
from termcolor import cprint

from utils.proteto_exception import ProtetoException


def fetch_build_records():
    """
    This method fetches the build record from the Radar DB, currently only take Radar QA in consideration
    """
    records = {}
    component_names_list = input_dict.get("component_name")
    component_versions_list = input_dict.get("component_version")
    if not isinstance(component_names_list, list) and not isinstance(component_names_list, list):
        raise ProtetoException("Please put component name(s) and component version(s) as list in config file")
    if len(component_names_list) != len(component_versions_list):
        raise ProtetoException("Component Names and Versions provided are not equal")

    username, password = RadarCred.get_cred()
    radar_portal_obj = RadarApi(username, password)

    for i in range(len(component_names_list)):
        records[i] = radar_portal_obj.get_build_records(component_name=component_names_list[i],
                                                        component_version=component_versions_list[i])

    # print build fetching related details
    print_results_header()

    for j in range(len(records)):
        print("\n")
        print("**"*50)
        cprint("Component Name: {0}".format(component_names_list[j]), 'cyan')
        cprint("Component Version: {0}".format(component_versions_list[j]), 'cyan')

        # Process the records returned from Radar DB
        read_records(records.get(j))



def print_results_header():
    Log.step("Build Results")
    utc_time = datetime.utcnow()
    initial_time = utc_time - timedelta(days=input_dict.get("report_days"))
    initial_date = datetime.date(initial_time)
    final_date = datetime.date(utc_time)

    cprint("All timestamps are considered in GMT", 'blue', attrs=['bold', 'underline'])
    cprint("Looking for builds in past {0} days".format(input_dict.get("report_days")), 'cyan')
    cprint("Initial Date: {}".format(initial_date), 'cyan')
    cprint("Final Date: {}".format(final_date), 'cyan')
    cprint("Report will be created for builds triggered between \"{0} 06:00AM\" and \"{1} 06:00AM\""
           .format(initial_date, final_date), 'cyan')


def read_records(records_dict):
    """
    This method processes the records returned from Radar DB.
    It compares that the timestamp of the builds records returned should fall in between the date range.
    """
    milestones_dict = {}
    build_passed = 0
    build_failed = 0
    other_milestones = 0
    builds = 0
    total_builds = len(records_dict['response'])
    # Loop through the returned records
    for i in range(total_builds):
        # Compare/Validate the timestamp of the build record
        return_val = validate_timestamp(records_dict['response'][i]['TimeStamp'])
        if return_val == 0:
            builds = builds + 1
            if records_dict['response'][i]['PromotionState'] >= 20:
                build_passed = build_passed + 1
            elif records_dict['response'][i]['PromotionState'] == 0 or \
                    records_dict['response'][i]['PromotionState'] == 10:
                build_failed = build_failed + 1
            else:
                milestones_dict.update({"Orbit Build Number - {0}".format(records_dict['response'][i]['BuildNumber'])
                                        : records_dict['response'][i]['BuildMilestoneName']})
                other_milestones = other_milestones + 1

    cprint("Total Builds Processed: {0}".format(builds), 'magenta')
    cprint("Build Passed: {0}".format(build_passed), 'magenta')
    cprint("Build Failed: {0}".format(build_failed), 'magenta')
    if other_milestones != 0:
        cprint("Builds at Other Milestones: {0}".format(other_milestones), 'magenta')
        print("Other milestones found are: {0}".format(milestones_dict))

    cprint("Success Rate: {0}%".format((build_passed / builds) * 100), 'green')
    cprint("Failure Rate: {0}%".format((build_failed / builds) * 100), 'red')
    if other_milestones != 0:
        cprint("Others: {0}%".format((other_milestones / builds) * 100), 'yellow')
    print("--" * 50)


def validate_timestamp(timestamp_val):
    """
    This method fetches the timestamp from the build record and compares it with the initial and final date range.
    Returns:
          0 if build record timestamp lies in provided date range
          -1 if build record timestamp is before initial date
          1 if build record timestamp is after final date (which cannot happen in any case as the final date is the
          current timestamp in GMT time)
    """
    timestamp_str = timestamp_val
    timestamp_str = timestamp_str.replace("-0", "-")

    timestamp_list = timestamp_str.split(" ")

    date_list = timestamp_list[0].split("-")
    time_list = timestamp_list[1].split(":")
    hours = time_list[0].replace("0", "") if time_list[0].startswith("0") else time_list[0]
    minutes = time_list[1].replace("0", "") if time_list[1].startswith("0") else time_list[1]
    hours = hours if hours else 0
    minutes = minutes if minutes else 0

    curr_date = datetime(int(date_list[0]), int(date_list[1]), int(date_list[2]),
                         int(hours), int(minutes))

    initial_comp_date = datetime.utcnow() - timedelta(days=input_dict.get("report_days"))
    initial_comp_date_list = get_date_as_list(initial_comp_date.date())
    final_comp_date = datetime.utcnow()
    final_comp_date_list = get_date_as_list(final_comp_date.date())

    initial_comp_date = datetime(int(initial_comp_date_list[0]), int(initial_comp_date_list[1]),
                                 int(initial_comp_date_list[2]), 6, 0)

    final_comp_date = datetime(int(final_comp_date_list[0]), int(final_comp_date_list[1]),
                               int(final_comp_date_list[2]), 6, 0)
    if curr_date < initial_comp_date:
        return -1
    elif curr_date > final_comp_date:
        return 1
    else:
        return 0


def get_date_as_list(date_object):
    """
    This method replace 0 and splits the datetime date object.
    Return:
        Date as a list
    """
    date_list = str(date_object).replace("-0", "-").split("-")
    return date_list


if __name__ == '__main__':
    fetch_build_records()

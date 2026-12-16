# Config Id(s) for which active leases needs to be found
config_id = [28934, 35239, 35238]
cda_environment = "Staging"

# Setting up this to True will remove the leases else it will just print out the leases which will get removed
free_up_leases = False

# Filters for lease(s) removal
# Filter-1: Remove all :: This will remove all the leases for a given config
remove_all = False

# Filter-2: By Timestamp (Time Range) :: This will remove all the leases between the provided timestamp and current time
remove_by_timestamp = False
hour_range = 0
minutes_range = 0

# Filter-3: Leases by Author :: This will remove all the leases by Author Name
remove_by_author_name = False
author_name = "corpzone\\mmishra"

# Filter-4: By Timerange :: This will remove all the leases falling in given time range
# Example: "25-05-2021 16:15" i.e., provide full timestamp in 24 hours format
# End time should be greater than start time which means start time is initial time and end time is final time
# for search criteria.
remove_by_time_range = False
end_range = "25-05-2021 16:40"
start_range = "22-05-2021 00:00"


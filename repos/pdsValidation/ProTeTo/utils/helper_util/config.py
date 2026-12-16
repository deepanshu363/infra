__copyright__ = "Copyright 2022, Trellix"
__author__ = "shravan.bommu@trellix.com"

win_username = ""
win_password = ""

linux_username = ""
linux_password = ""
mac_username = ""
mac_password = ""

source_file = r"C:\Users\sbommu\Desktop\license.dat"
win_destination = r"C:\license.dat"
linux_destination = r"/home/orbit/license.dat"
mac_destination = r"/Users/orbit/license.dat"


input_data = [
    {"os": "win", "ip_list": ["10.26.52.54", "10.26.52.48"], "username": win_username, "password": win_username, "command": "send_file"},
   {"os": "linux", "ip_list": [], "username": linux_username, "password": linux_password, "command": "send_file"},
   {"os": "mac", "ip_list": [], "username": mac_username, "password": mac_password, "command": "send_file"},
]

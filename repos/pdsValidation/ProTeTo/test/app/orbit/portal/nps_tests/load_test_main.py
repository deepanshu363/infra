from test.app.orbit.portal.nps_tests.nps_tests_config import trigger_all_windows, trigger_win_lin, trigger_all_linux, \
    trigger_all_osx, trigger_non_windows
from test.app.orbit.portal.nps_tests.win_linux import win_lin_main
from test.app.orbit.portal.nps_tests.all_windows import all_win_main
from test.app.orbit.portal.nps_tests.all_linux import all_linux_main
from test.app.orbit.portal.nps_tests.all_osx import all_osx_main
from test.app.orbit.portal.nps_tests.non_windows import non_windows_main

"""
This script is a wrapper to trigger the script depending of parameters value is config file
"""
if trigger_win_lin:
    win_lin_main()
if trigger_all_windows:
    all_win_main()
if trigger_all_linux:
    all_linux_main()
if trigger_all_osx:
    all_osx_main()
if trigger_non_windows:
    non_windows_main()

import platform
import subprocess
from orbit_pypeline.lib.common import POWEROFF_COMMANDS

def power_off():
    system = platform.system()
    subprocess.run(POWEROFF_COMMANDS[system])

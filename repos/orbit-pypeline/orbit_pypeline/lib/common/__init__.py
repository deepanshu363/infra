#Map for the power off commands, waits 60 seconds and then shuts down
POWEROFF_COMMANDS = {
    "Windows" : "shutdown -s -f -t 60",
    "Linux" : "shutdown -h +1",
    "Darwin" : "shutdown -h +1"
}

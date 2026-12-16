The scripts directory will help in setting up environment for ProTeTo test scripts executions.
Minimum software(s) requirements:
    a. Python 3.8
    b. pip

Steps to setup the environment:
    1. Open a terminal/command prompt and change the directory to scripts directory.
    2. Execute the python script with the command: python setup_env.py
    3. For Linux: Once the execution completes, please start a new terminal or execute the below command:
        source /home/<user>.bashrc
        For Windows: Please start a new terminal

Execution of testing scripts:
Once the environment is successfully setup, any testing scripts can be executed from terminal.
Sample execution command:
    python C:/Users/PDS/ProTeTo/test/app/radar/portal/test_login_logout.py
    python /home/PDS/ProTeTo/test/app/radar/portal/test_login_logout.py
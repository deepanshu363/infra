@ECHO OFF
SET https_proxy=
SET APP_HOME=%~dp0
IF "%APP_HOME%" == "" SET APP_HOME=.
SET PYTHON_HOME="c:\Tools\orbit-pypeline\Python3"

(CALL %PYTHON_HOME%\python3 --version || ECHO | FIND "Python 3") >NUL 2>&1
IF %ERRORLEVEL% == 0 GOTO SET_PYTHON_1

(CALL %PYTHON_HOME%\python --version || ECHO | FIND "Python 3") >NUL 2>&1
IF %ERRORLEVEL% == 0 GOTO SET_PYTHON_2

(CALL python --version || ECHO | FIND "Python 3") >NUL 2>&1
IF %ERRORLEVEL% == 0 GOTO SET_PYTHON_3

ECHO ERROR: Cannot find Python 3 interpreter in %PYTHON_HOME% or %%PATH%%
EXIT /b 2

:SET_PYTHON_1
SET PYTHON=%PYTHON_HOME%\python3
SET PIP=%PYTHON_HOME%\Scripts\pip3
SET VENV_PYTHON=python3
GOTO CHECK_PYPELINE_VERSION

:SET_PYTHON_2
SET PYTHON=%PYTHON_HOME%\python
SET PIP=%PYTHON_HOME%\Scripts\pip
SET VENV_PYTHON=python
GOTO CHECK_PYPELINE_VERSION

:SET_PYTHON_3
ECHO WARN: Cannot find Python 3 interpreter in %PYTHON_HOME%. Trying the %%PATH%%. This might not be compatible.
SET PYTHON=python
SET PIP=pip
SET VENV_PYTHON=python

:CHECK_PYPELINE_VERSION
IF "%ORBIT_PYPELINE_VERSION%"=="" (
    ECHO ERROR: %%ORBIT_PYPELINE_VERSION%% is not set
    ECHO For a list of available versions, please see https://github.trellix.com/trellix-utilities/orbit-pypeline/releases/
    EXIT /b 3
)
REM Allow the user to override the VENV folder location
IF "%ORBIT_PYPELINE_VENVS_FOLDER%"=="" (
    SET VENV="%APP_HOME%\venvs\%ORBIT_PYPELINE_VERSION%"
) ELSE (
    SET VENV="%ORBIT_PYPELINE_VENVS_FOLDER%\%ORBIT_PYPELINE_VERSION%"
)

IF NOT EXIST %VENV% (
    REM make venv if we don't have one
    CALL %PYTHON% -m venv %VENV%  1>&2
    CALL "%VENV%\Scripts\activate.bat" 1>&2
    REM some versions of python come with a versions of pip so old that it doesn't recognise
    REM the --extra-index-url option, so let's upgrade pip to make sure we have the latest
    CALL %VENV_PYTHON% -m pip install pip --upgrade --no-warn-script-location --index-url=https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple 1>&2
    REM orbit_pypeline is installed from artifactory, while all its other dependencies are installed from pypi.org
    CALL %VENV_PYTHON% -m pip install ^
        --index-url=https://artifactory.trellix.com/artifactory/api/pypi/pds-pypi-virtual/simple ^
        "orbit_pypeline==%ORBIT_PYPELINE_VERSION%" --no-warn-script-location 1>&2
) ELSE (
    REM activate the existing venv
    CALL "%VENV%\Scripts\activate.bat" 1>&2
)
REM call the orbit_pypeline module with this script's arguments
CALL %VENV_PYTHON% -m orbit_pypeline %*
EXIT /b %ERRORLEVEL%

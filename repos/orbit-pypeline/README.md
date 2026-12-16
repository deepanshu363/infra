# orbit-pypeline

## Introduction
orbit-pypeline is a standalone library written in Python which
integrates with Radar and can perform a number of build tasks.


## Installation
1. Copy the `orbit` (linux and mac) or the `orbit.cmd` (windows) wrapper to the location of your choice
2. Optionally, add the wrapper location to `PATH`
3. Execute the wrapper from a shell


## Execution
```sh
# if the orbit wrapper is in $PATH
orbit module command --parameter=value
```


## Command reference
* [radar](./refs/radar.md)
* [cda](./refs/cda.md)
* [jenkins](./refs/jenkins.md)
* [version](./refs/version.md)
* [avscan](./refs/avscan.md)


## User Guide
* [cda](./refs/cda_user.md)


## Virtual environment for development
The steps below show how to create a new virtual environment, test and execute the program.

```sh
#!/bin/bash

# initialise a new virtual environment
python3 -m venv venvs/local
# activate the environment
source venvs/local/bin/activate
# install the dependencies
pip3 install -r requirements.txt
# run the program locally
python3 -m orbit_pypeline module command --parameter=value
# run the unit tests
pytest --cov=orbit_pypeline --cov-report html --cov-report term tests
```

Additional commands for packaging.
Also see [./.ci/clean-build-test.sh](./.ci/clean-build-test.sh)
```sh
# generate the docs
python3 -m pydoc -w $(python3 -m pydoc -k orbit_pypeline 2> /dev/null)
mkdir -p docs
mv *.html docs
# build and package
python3 setup.py bdist_wheel
# install the package locally
pip3 install dist/*.whl
# execute the installed program
python3 -m orbit_pypeline module command --parameter=value
```

## Adding a dependency

If you're adding a development package, make a pip install,
add your package, freeze the dependency list and commit the result.

```sh
pip3 install -r requirements.txt
pip3 install my_new_dependency
pip3 freeze > requirements.txt
```

If you're adding a runtime dependency, run through the above steps,
then also add the dependency to the list of runtime dependencies in `setup.py`.

# Purpose

This directory contains scripts to analyze the amount
of storage that Orbit uses in Artifactory for docker images.

# Dependencies
Install python `3.11` first, then create and activate virtual environment and python dependencies.

```sh
./venv.sh
source ./venv/bin/activate
```

# Downloading the data

First, let's export the credentials for Radar and Artifactory.
```sh
export ARTIFACTORY_USERNAME='my artifactory username goes here'
export ARTIFACTORY_PASSWORD='my artifactory password goes here'
export RADAR_TOKEN='my radar auth token goes here'
```

Then we can download the Artifactory listings. The listings are downloaded one sub-folder at a time and the process can be interrupted and restarted. It takes a few minutes, so go get a coffee.

The CSV files will be saved to `./cache/artifactory`.
```sh
python helpers/download-artifactory.py
```

Then we can download the list of docker images that are configure in radar PROD.

The CSV files will be saved to `./cache/radar`.
```sh
python helpers/download-radar.py
```

If you need to get up-to-date listings, delete the `./cache` folder before executing the `download-*.py` scripts.
sh
```
rm -rf ./cache
```

# Data analysis

Now that the required data is downloaded, we can analyze it.

Open the [`./analyze.ipynb`](`./analyze.ipynb`) notebook and follow each step.

At the end of the execution, we will have the results as CSV files in the [`./data`](./data) folder, along with some charts and tables in the notebook itself.

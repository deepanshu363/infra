# Radar client pipelines

All the pipelines are configured in [Launchpad](https://radar.orbit.corp.entsec.com/Launchpad/Jobs) and live on a dedicated [Jenkins server](http://jenkins.orbit.corp.entsec.com/product/radar/job/Radar/job/Radar_Client/). The builds are available in [Radar](https://radar.orbit.corp.entsec.com/Product/Radar/Builds/Radar_Client).

## auto-merge
* Merges the `base` branch of open pull requests into their `head` branch
* If the merge cannot be performed cleanly, it fails silently
* Executes against `master` and `4.*` branches in `trellix-utilities`
* Does not report any status to GitHub

## ci
* Fast continuous integration pipeline
* Compiles source and runs unit tests
* Executes against pull requests and some branches in `trellix-utilities`
* Reports status to GitHub as `jenkins/pr-merge`

## coverage
* Code coverage comparison pipeline
  1. Compiles source for the `base` and merged `head` branches of a pr
  1. Executes unit tests against both checkouts
  1. Comments on the pull request with the code coverage percentage difference
* Executes against pull requests only in `trellix-utilities`
* Reports status to GitHub as `jenkins/pr-head`

## docker
* Creates a docker container and publishes it to artifactory
* Pipelines that don't explicitly require a virtual machine run inside this container
* Executes against `master` branch in `trellix-utilities`
* Does not report any status to GitHub

## standard
* Slow pipeline for creating releasable packages
* Compiles source, runs unit tests, packages the app and publishes the docker image to artifactory
* Executes against `master` and `4.*` branches in `trellix-utilities`
* Reports status to GitHub as `jenkins/branch`

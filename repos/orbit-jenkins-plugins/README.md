# orbit-jenkins-plugins

## Introduction

This repository contains a collection of plugin that are used by the Jenkins server that are part of the Orbit build system.

## Build

```sh
mvn clean package
```

## github-branch-build-strategies-plugin

This plugin provides a branch build strategy that allows the user to skip scheduling an initial build for a branch or pull request when the status of the checks reported into GitHub for that ref is already set to `SUCCESS`.

## clean-log

This plugin provides a clean `progressiveText` endpoint.

### Usage

After installing the plugin, send the HTTP GET request to `cleanLogText/progressiveText` instead of `logText/progressiveText`.

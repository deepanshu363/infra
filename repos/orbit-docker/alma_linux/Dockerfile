# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus
FROM  --platform=linux/amd64 artifactory.trellix.com/orbit-dockerhub-remote/almalinux:latest

#Setting the proxy
INCLUDE+ config/Dockerfile
INCLUDE+ config/alma_linux/Dockerfile.before
INCLUDE+ config/alma_linux/Docker.DNFInstall

INCLUDE+ config/alma_linux/Dockerfile.after
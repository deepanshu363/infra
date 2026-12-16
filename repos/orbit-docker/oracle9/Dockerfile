# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus
FROM artifactory.trellix.com/orbit-dockerhub-remote/oraclelinux:9

#Setting the proxy
INCLUDE+ config/Dockerfile
INCLUDE+ config/oracle/Dockerfile.before
INCLUDE+ config/oracle/Docker.DNFInstall

INCLUDE+ config/oracle/Dockerfile.after
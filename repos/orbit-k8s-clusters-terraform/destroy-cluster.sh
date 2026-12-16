#!/bin/bash
read -p "Please provide the environment: "  ENVIRONMENT

rm -rf /home/orbit/.ssh/known_hosts
cd ${ENVIRONMENT}
rm -rf ansible
cp -r ../ansible ansible
export ANSIBLE_HOST_KEY_CHECKING=False
terraform destroy
export ANSIBLE_HOST_KEY_CHECKING=
rm -rf *tfstate*
rm -rf ansible

#!/bin/bash

set -e

read -p "Please provide the environment: "  ENVIRONMENT
rm -rf /home/orbit/.ssh/known_hosts
if [ "$ENVIRONMENT" == "PROD" ]
then
        pem_value="/home/orbit/aws_pem_keys/prod/OrbitEc2ProdPEM.pem"
else
        pem_value="/home/orbit/aws_pem_keys/dev_qa/OrbitEc2DevPEM.pem"
fi

git submodule update --init
cd ${ENVIRONMENT}
rm -rf join_token.gpg
rm -rf ansible
cp -r ../ansible ansible

terraform init
terraform apply -auto-approve

cd ansible/cluster
sed -i.bak 's/%REDHAT_ACTIVATION_KEY%/'$REDHAT_ACTIVATION_KEY'/' env_variables
sed -i.bak 's/%REDHAT_ORG_ID%/'$REDHAT_ORG_ID'/' env_variables
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v prerequisites.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v update_hosts.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v extend-disk.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v setup-master-node.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v setup-worker-node.yml
ansible-playbook -i ../../config/hosts_aws -b -u ec2-user --key-file=${pem_value} -v setup-worker-node-aws.yml
cd ../jenkins
DOCKER_LOGIN_USERNAME_ENV="DOCKER_LOGIN_USERNAME_${ENVIRONMENT}"
DOCKER_LOGIN_PASSWORD_ENV="DOCKER_LOGIN_PASSWORD_${ENVIRONMENT}"
sed -i.bak 's/%DOCKER_LOGIN_USERNAME%/'${!DOCKER_LOGIN_USERNAME_ENV}'/' env_variables
sed -i.bak 's/%DOCKER_LOGIN_PASSWORD%/'${!DOCKER_LOGIN_PASSWORD_ENV}'/' env_variables
sed -i.bak 's/%DOCKER_LOGIN_EMAIL%/'${!DOCKER_LOGIN_USERNAME_ENV}'/' env_variables
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v install-worker-tools.yml
ansible-playbook -i ../../config/hosts_aws -b -u ec2-user --key-file=${pem_value} -v install-worker-tools-aws.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v create-jenkins-service.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v label-nodes.yml

cd ../..
rm -rf join_token

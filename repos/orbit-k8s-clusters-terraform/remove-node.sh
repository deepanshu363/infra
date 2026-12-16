#!/bin/bash
read -p "Please provide the environment: "  ENVIRONMENT

rm -rf /home/orbit/.ssh/known_hosts
cd ${ENVIRONMENT}
rm -rf ansible
cp -r ../ansible ansible
terraform init
terraform apply -var 'action=remove_worker' -auto-approve
cd ansible/cluster
sed -i.bak 's/%REDHAT_ACTIVATION_KEY%/'$REDHAT_ACTIVATION_KEY'/' env_variables
sed -i.bak 's/%REDHAT_ORG_ID%/'$REDHAT_ORG_ID'/' env_variables
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v update_hosts.yml
ansible-playbook -i ../../config/hosts -b -u root -e "ansible_ssh_pass=$ROOT_PASSWORD ansible_become_pass=$ROOT_PASSWORD" -v remove-node.yml

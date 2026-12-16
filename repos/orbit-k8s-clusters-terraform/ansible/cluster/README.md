# cluster ansible
This section contains playbooks for setting up a Kubernetes cluster. 

### Host file

The playbooks use the hosts file to determine the IPs of the master and worker nodes. 

This repository contains a sample hosts file, which can be modified and used. 
Add the name and IP of the master node under [kubernetes_master_nodes] and list all the worker nodes under [kubernetes_worker_nodes]. 
Example:

```ini
[kubernetes_master_nodes]
dev-k8s-master ansible_host=10.24.12.1

[kubernetes_worker_nodes]
dev-k8s-worker-0 ansible_host=10.24.12.2
dev-k8s-worker-1 ansible_host=10.24.12.3
dev-k8s-worker-2 ansible_host=10.24.12.4

[kubernetes:children]
kubernetes_worker_nodes
kubernetes_master_nodes
```

In case you are following the add node workflow you will need to create 2 files. 
One as the example above and one with only the worker nodes that are added. 
In the following example the only worker that we are adding is dev-k8s-worker-2

```ini
[kubernetes_worker_nodes]
dev-k8s-worker-2 ansible_host=10.24.12.4
```

### Environment variables file
Substitute the %MASTER_IP% in the env_variable for the master IP of the cluster.

If you are running the remove_node.yml playbook you will also need to add a list of nodes to be removed under "remove_node:". Example:

```yaml
remove_nodes:
- centos7-worker10
- centos7-worker11
```

### How to run a playbook

Before each run ensure that the hosts and env_variables files are up to date.

```sh
ansible-playbook -i <HOSTFILE_LOCATION> -b -u <SSH_USERNAME> -e "ansible_ssh_pass=<SSH_PASSWORD> ansible_become_pass=<ROOT_PASSWORD>" -v <PLAYBOOK_LOCATION>
```

Where
* HOSTFILE_LOCATION - the location of the host file that contains the names and IPs of the master and worker nodes
* SSH_USERNAME - The username to be used by ansible to log into the VM
* SSH_PASSWORD - The password to be used by ansible to log into the VM
* ROOT_PASSWORD - The root password of the VM
* PLAYBOOK_FILENAME - The location of the file playbook to execute

Example:
```sh
ansible-playbook -i config/hosts -b -u root -e "ansible_ssh_pass=myRo0tPassword ansible_become_pass=myRo0tPassword" -v prerequisites.yml
```

### Create a cluster

The following playbooks are ran for a brand new cluster (In that order):
* prerequisites - Runs for all nodes
* update_hosts - Runs for all nodes
* setup-master-node - Runs for the master node
* setup-worker-node - Runs for all the worker nodes

### Add a node

The following playbooks are ran for a brand new cluster (In that order):

* update_hosts - Runs for all nodes
* prerequisites - Runs only for the newly added nodes
* setup-worker-node - Runs only for the newly added nodes

### Remove a node
The following playbooks are ran for a brand new cluster (In that order):

* update_hosts - Runs for all nodes
* remove-node - Runs for the master node

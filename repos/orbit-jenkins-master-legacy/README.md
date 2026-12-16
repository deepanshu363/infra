## Orbit Jenkins master virtual machine template

### Packer

```packer.pkr.hcl``` contains the details for the GCP connection and configuration, as well as the reference for the Ansible playbook to execute during VM provisioning.

### Ansible

```playbook.yml``` is the entry point for provisioning, it sets up variables and invokes the roles. The Jenkins role is taken from [geerlingguy](https://github.com/geerlingguy/ansible-role-jenkins/) and is installed via ansible-galaxy.
- ```roles/orbit``` copies the JCASC yaml file and sets up systemd overrides for environment variables

```requirements.yml``` outlines the pre-requisite roles required to be installed, using ansible-galaxy
- ```centos``` upgrades yum packages and imports orbit's SSH public key
- ```compliance``` installs MA and ENSL

#### Runtime provisioning

The provisioning service will decrypt and inject the secrets into the JCASC configuration files while provisioning a running VM from the VM template using the script from ```roles/orbit/files/configure.py``` which will be located at ```/home/orbit/configure.py```.

Optionally, these other environment variables may be set:
 * ```PRODUCT_NAME``` (defaults to ```None```)
 * ```VM_SIZE``` (defaults to ```small```)
 * ```ORBIT_ENVIRONMENT``` (defaults to ```dev```)

Sample usage:
```sh
$ /home/orbit/configure.py
```

Note that by default and live VM provisioned from a template will be pre-configured for the DEV
environment, but it will be missing all secrets from its configuration.

### Testing Ansible roles with Molecule

```Molecule``` is designed to aid in the development and testing of roles.
Roles using Molecule will have an additional ```molecule/default``` folder.

- ```molecule.yml``` is the central configuration entrypoint for Molecule. With this file, you can configure each tool that Molecule will employ when testing your role.
- ```playbook.yml ``` is the playbook file that contains the call site for your role. Molecule will invoke this playbook with ansible-playbook and run it against an instance created by the driver.
- ```tests ``` is the tests directory, which allows you to write specific tests against the state of the container after your role has finished executing. Molecule uses TestInfra as the default Verifier. 

To Run Molecule tests for a role
- ```cd ``` into the directory of the role you are testing. There should be a ```molecule ``` folder in the directory.
- ```molecule test ``` will create the docker container, execute the tasks for this role on the container, and run any tests in the ```tests ``` folder , and tear down the container
- ```molecule create/destory ``` will create/destroy the docker container that is specified in ```molecule.yml ```
- ```molecule converge ``` will create docker container (if it doesn't exist), run the tasks on the container, and leave the container up
- ```molecule verify ``` will create docker container if it doesn't exist), run the tasks on the container, run the verification tests, and leave the container up

### Updating Git Submodules

The following steps should be carried out if you need to update any Git Submodules in this repository.
```
$ git submodule init
$ git submodule update
$ cd <submodule_directory>
$ git checkout master
$ git pull origin master
$ cd <root_github_directory>
$ git add/commit/push
```

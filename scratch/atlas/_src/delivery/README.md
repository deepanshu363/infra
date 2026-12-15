# Orbit infrastructure configuration as code and delivery

This project is used to deploy radar and the provisioner to on-prem servers using Ansible.

The deployments are performed by the [orbit-delivery](https://jenkins.orbit.corp.entsec.com/product/orbit_pipelines/job/Orbit_Pipelines/job/orbit-delivery/job/continuous-delivery/) Orbit job.

The docker images are located in Artifactory:
- [Radar client](https://artifactory.trellix.com/ui/native/orbit-docker-local/radar/client/)
- [Radar backend](https://artifactory.trellix.com/ui/native/orbit-docker-local/radar/backend/)

# orbit-pypeline

[Back to index](../README.md)

## nps

Commands for integration with NPS

### Usage

To see all options:
```sh
orbit nps --help
```

### Authentication

Before any `nps` commands are issued, the following variables will need to be exported:

```sh
export CDA_USERNAME=my_cda_username
export CDA_PASSWORD=my_cda_password
export RADAR_TOKEN=my_radar_token
```

### Provision Node
You can lease pod using the `provision-node` command. The command will print the lease details.

```sh
orbit nps provision-node --label w2k16_latest --product-name my-product-name --os Windows --vsphere-folder DEV --cpu 2 --memory 8
```

### Connect node
You can connect a provisioned node to a Jenkins master instance using the `connect-node` command.

```sh
orbit nps connect-node --ip-address 10.10.10.10 --node-name my-build-node-name --jenkins-url https://example.com --jnlp-secret 123456
```

### Release node
You can free the lease for a pod using the `release-node` command.

```sh
orbit nps release-node --job-guid '91cb5afb-8356-49ff-8eba-067453071b09'
```

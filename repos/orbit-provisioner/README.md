# orbit-provisioner

The orbit provisioner is used to provision, configure, restart, lookup and destroy Jenkins virtual machines for Orbit.

# Prerequisites

The project is set up with the same stack and in the same spirit as [`radar-backend`](https://github.trellix.com/trellix-utilities/radar-backend). Please check the radar-backend [wiki](https://github.trellix.com/trellix-utilities/radar-backend/wiki/02.-Development-Setup).

The .Net SDK version 8.0.407 is required and Visual Studio is recommended.

# Build

If Visual Studio is not available, it is possible to create a build using the below commands:

```sh
dotnet build
dotnet test
dotnet publish
```

# Usage

The radar backend will write directly into the message queues that the provisioner listens to, but there are also HTTP APIs available in the [`ProvisionerController`](./Provisioner/Api/ProvisionerController.cs) to manually perform a provisioning operation.

# CI/CD

The CI/CD pipeline is defined in [Jenkinsfile](./Jenkinsfile) and is executed in the [Orbit Pipelines](https://radar.orbit.corp.entsec.com/Product/Orbit%20Pipelines/Builds/orbit-provisioner) product.

The docker images are published to the [`orbit-docker-local`](https://artifactory.trellix.com/ui/native/orbit-docker-local/orbit-provisioner/provisioner/) Artifactory repository.

# Contact

- Google chat [Orbit Support (Public)](https://chat.google.com/room/AAAAl9h5UqQ?cls=7)
- [Contact Us](https://enterprisetools.atlassian.net/wiki/x/_gBFJw)
- [Help documentation](https://enterprisetools.atlassian.net/wiki/x/LQBFJw)

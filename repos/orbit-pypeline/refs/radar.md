# orbit-pypeline

[Back to index](../README.md)

## radar

Commands for integration with Radar

### Usage

To see all options:
```sh
orbit radar --help
```

To see all options for an individual command:
```sh
orbit radar -E dev get-build-milestone-history --help
```

### Environment selection

Use the `-E` or `--environment` manadatory flag to select `dev`, `qa` or `prd/prod`
to select in what context to run your commands.

### Authentication

As a user account:

```sh
export RADAR_USERNAME=dave
export RADAR_PASSWORD=daveisawesome

$ orbit radar -E dev get-build-milestone-history -b 12345
```

As a service account:

```sh
export RADAR_USERNAME=robot
export RADAR_PASSWORD=robotisawesome
export RADAR_ACCOUNT=SERVICE

$ orbit radar -E dev get-build-milestone-history -b 12345
```

Using a pre-issued token:

```sh
export RADAR_TOKEN=abcdefgh

$ orbit radar -E dev get-build-milestone-history -b 12345
```

To avoid re-authentication for every command invocation, it is advisable to cache the authentication token, as below. This option will cache the token as soon as it is available and make it available for reuse.

You _must_ delete the token file at the end of your session.

```sh
export RADAR_USERNAME=robot
export RADAR_PASSWORD=robotisawesome
export RADAR_TOKEN_FILE=token.txt

$ orbit radar -E dev get-build-milestone-history -b 12345

# issue all the other commands that you need, then clean up
$ rm -f token.txt
```

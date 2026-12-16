# Where do I start?

- Start by reading the [project wiki](https://github.trellix.com/trellix-utilities/radar-client/wiki). It contains useful development info. Examples:

  - Architecture
  - Development Setup
  - Development Workflow
  - Run, Test, Build commands

- Access the project in JIRA
  - Check the [PDS_Build project backlog in JIRA](https://jira.trellix.com/secure/RapidBoard.jspa?rapidView=2451). All work done on `radar-client` should be tracked in a JIRA issue. This includes epics, stories & bugs. Note that the client is closely developed with the [`radar-backend`](https://github.trellix.com/trellix-utilities/radar-backend/) component which is managed in the same project backlog.


# Conventions

## Testing conventions

- All code changes must be unit tested
- Run `yarn ci` to test all code and get the code coverage metric breakdown.
- You can run testing in watch mode as you develop: Run `yarn test`. This will execute tests for code you have changed locally.
- Specific tests can be executed with `yarn test PATTERN`, where `PATTERN` is a regular expression that matches the path to a file that contains tests. Otherwise press `p` while executing the tests and type in a pattern.
- Partial code coverage can be generated with `yarn test --coverage`

More details available in the [Testing](https://github.trellix.com/trellix-utilities/radar-client/wiki/08.-Testing) wiki page

## Branching convention

Development work is done on `master`

Feature request branches are created off `master`. Feature request branches are merged back to `master` using a Pull Request.

When sufficient work is done on `master`, a new release branch is created to contain commits relevant to that release.

Radar Servers:

- [Development](https://radar-dev.orbit.corp.entsec.com/): runs off master
- [QA](https://radar-qa.orbit.corp.entsec.com/): runs off a chosen version (e.g. current release version + 1)
- [Production](https://radar.orbit.corp.entsec.com/): runs off the latest released version

## Commit messages convention

You should write commit message using [best practise](https://chris.beams.io/posts/git-commit/)

Note that all commits from a PR _must_ be squashed on merge.

## How to create a Pull Request

**Prerequisites**

Each PR must have an associated JIRA issue.

If your work does not have a relevant JIRA issue, create the issue through the [Contact Us](https://confluence.trellix.com/display/PDS/Build+Contact+Us) page.

> For all non-trivial changes, we recommend agreeing on the feature/bug fix design with the Radar Team before beginning development. This design should be included in the JIRA issue and reviewed there also.

Recommended PR guidelines available in the wiki section [Code Reviews](https://github.trellix.com/trellix-utilities/radar-client/wiki/04.-Code-Reviews)

## How to submit feature request

See [Development Workflow in the wiki](https://github.trellix.com/trellix-utilities/radar-client/wiki/03.-Development-Workflow)

**Summary of steps**

1. [Fork](https://help.github.com/en/articles/fork-a-repo) the radar-client repository.
2. Within your fork, create a local branch off `master`. Name the branch by the associated JIRA id. Example: `PDSBUIL-1234`
3. Commit to the new branch.
4. Add unit tests and ensure test coverage does not decrease.
5. Push the branch to your forked repo.
6. Create a PR from your repo to the radar-client repo. Assign Radar team members to the PR.

Mandatory requirements:

- All new code is unit tested
- Code coverage does not fall below 75%

**PR checklist**

All PR names should be of the format `[PDSBUIL-1234] <Short PR summary>` i.e. preceed the PR name with the name of the associated JIRA ticket.

- **Tests:** Is the new code tested? Do the tests sufficiently test reasonable permutations/scenarios? Are there links to test results? Do all tests pass?
- **Related:** Ensure the changes relate to one related piece of work i.e. the original JIRA issue. Always use one PR to one JIRA issue. Apart from minor style/formatting changes, it should not include separate, unconnected pieces of work.
- **Requirements & Design:** Is it fulfilling the JIRA issue requirements (DoD) & does it implement the agreed feature design?
- **Well Commented:** Is it well commented?
- **Well Formatted:** Is it well formatted?

## How to submit bug reports

Submit a bug in [Contact Us](https://confluence.trellix.com/display/PDS/Build+Contact+Us)

# Build process

Radar client is built in [Orbit](https://jenkins.orbit.corp.entsec.com/product/radar/job/Radar/job/Radar_Client/).

Details in our [pipelines](.orbit).

Deployments to the Radar servers are currently a manual process (i.e. no CD available - yet).

# Helpful links

Radar uses the [React.js](https://reactjs.org/) UI framework.

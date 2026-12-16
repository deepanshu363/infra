# Where do I start?

## Set up your local Windows development environment:

1. Install [Microsoft Visual Studio 2022](https://my.visualstudio.com/Downloads?PId=8230)
    * Make sure that you add the `Entity Framework 6 Tools` component during the install
1. Install [Fine code coverage VS plugin](https://marketplace.visualstudio.com/items?itemName=FortuneNgwenya.FineCodeCoverage2022)
1. Install [SQL server 2019 developer edition](https://go.microsoft.com/fwlink/?linkid=866662)
1. Install [SQL server management studio 18](https://docs.microsoft.com/en-us/sql/ssms/download-sql-server-management-studio-ssms?view=sql-server-ver16#download-ssms)
1. [Fork](https://help.github.com/en/articles/fork-a-repo) the `radar-backend` repository. See **Summary of steps** section below for details.
1. Ensure SQL Server Authentication mode is set to `SQL Server and Windows Authentication mode` on your SQL server. [Instructions here](https://docs.microsoft.com/en-us/sql/database-engine/configure-windows/change-server-authentication-mode?view=sql-server-2014#to-change-security-authentication-mode)
1. Configure SQL server to listen on TCP port 1433. [Instructions here](https://docs.microsoft.com/en-us/sql/database-engine/configure-windows/configure-a-server-to-listen-on-a-specific-tcp-port?view=sql-server-ver16)
1. Ensure the SQL Server service is running on your machine:

   - Open [Windows Services](https://docs.microsoft.com/en-us/dotnet/framework/windows-services/how-to-start-services#to-manually-start-a-service-from-server-explorer). Search `Services` in Windows Search.
   - If the `SQL Server` service is not running, right click on the service, click on `Properties` -> click on the `Log On` tab in the Properties window. If the `NT Service\<SQL username>` is selected, remove the `Password` values and click `OK`.
   - The service now needs to be started/restarted - right click on the SQL Server service again and click on `Start` or `Stop` followed by `Start`. The Status should now be `Running`.
   - This step will need be be done every time you are connecting to the server and the server is not running.

1. Open MS SQL Management Studio. To connect to server, make sure `Server type` : `Database Engine`, `Server name` is your PC name and use `Windows Authentication`.
1. Request database backup files from admin. Save the files in C: drive.
1. When connected, right-click on `Databases` -> `Restore Database`.
	- For `source` click radio button `Device` Then click on the button on the right with 3 dots.
	- In the new window, click `Add` -> Browse to where the backup files are saved and click ok.
	- Do the same for the remaining backup files.

1. In MS SQL Management Studio, there are a few folders in the `Object Explorer` panel (Usually on the left).

	- Expand `Databases -> ` -> Expand `Radar` and `RadarTaxonomy` -> Expand `Security` -> Expand `Users` -> delete `radardb`.
	- Expand `Security` -> Expand `Logins` -> delete `radardb`.
	- Right-Click on `Logins` -> `New Login` -> `Login name` : `radardb` -> Tick `SQL Server authentiation` -> `Password` : `1234`.
	- Uncheck the three policies: `Enforce password policy`, `Enforce password Expiration` and `User must change password at next login`.
	- In the same window on the left, titled `select a page` -> click `User Mapping`.
	- For each backed up database, check its box, then check `db_datareader` and `db_datawriter`.

1. Open the Radar project by double clicking on `RadarBackend.sln`. Run the solution in Visual Studio in Debug mode (this will open the swagger api documentation on http://localhost:5289/)


### Access the APIs

> Ensure you first log into Radar with your corpzone a/c to register your username in the Radar DB

1. You can utilise the Radar Backend APIs using a REST client ([Postman](https://www.getpostman.com/) is recommended). The URL is http://localhost:5289/api/.


2. To log in use the Authenticate API: http://localhost:5289/api/Membership/Authenticate. To Authenticate to the APIs in a local instance, a token will be printed for you in the console.


3. You can run the Radar client locally to connect with your local instance of the backend:

- To point the client to your local backend instance check the [`radar-client`](https://github.trellix.com/trellix-utilities/radar-client) repository directly.

4. Take a recent database backup from the orbit file share and restore it on your local machine.


## Access the project in JIRA

- Check the [PDS build backlog in JIRA](https://jira.trellix.com/secure/RapidBoard.jspa?rapidView=2451). All work done on `radar-backend` should be tracked in a JIRA issue. This includes epics, stories and bugs. Note that the backend is closely developed with the `radar-client` component which is managed in the same project backlog.

# Conventions

## Testing conventions

> ALL code changes must be unit tested

### 1. Solution Structure

Currently the following layered structure is suggested for each Web API:

```
Web API*(Controller)* -> Service
Service -> Repository (Data Access Objects)
Service -> Library (Helpers etc.)
```


### 2. Unit Testing

The solution structure allows each layer to be unit tested independently. It is important to use Interfaces and use them to expose the public methods to external classes. This will allow the use of mocks.

The open source unit testing framework [NUnit](https://www.nunit.org/) is used. It is available on NuGet:

`Install-Package NUnit`

An open source substitute/mocking framework [NSubstitute](http://nsubstitute.github.io/) is used. It is available on NuGet:

`Install-Package NSubstitute`

### 3. Writing a Unit Test

#### 3.1 Create a new project

Start by creating a new project within the solution and call it the start up project name and append ".Test"

#### 3.2 Create a new test class for each of the classes to be tested and call it the class name and append "Test"

In the class, Define a Helper Private class which fetches all the needed mocked Dependencies required to run the Test in the form of a `Bundle` class

```c#
public class BomControllerTest
{
    private class TestBundle
        {
            public required IArtifactoryInstanceService ArtifactoryInstanceService { get; set; }
            public required IBomService BomService { get; set; }
            public required IGithubInstanceService GithubInstanceService { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required BomController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var artifactoryInstanceService = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var bomService = Dependencies.GetInstance<IBomService>();
            var githubInstanceService = Dependencies.GetInstance<IGithubInstanceService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                ArtifactoryInstanceService = artifactoryInstanceService,
                BomService = bomService,
                GithubInstanceService = githubInstanceService,
                TimeProvider = timeProvider,
                Controller = new BomController(artifactoryInstanceService, bomService, githubInstanceService, timeProvider),
            };
        }
  ...  test code ...
}
```

#### 3.3 Create a new test method for each of the methods to be tested and call it the method name and append "Test"

Each test method must utilise the Mocks defined in `Radarbackend > Mocks`.

```c#
[Test]

public void BuildDependencyGraphTest()
{
   ..... code .....
}
```

#### 3.4 Using mocks

Use mocks in order to test a single unit and not drill down and execute code which is not in that unit code.
Mocks need to be wired into the code through the `RadarTests > Dependencies.cs` file in the structure followed in the file.

```c#
var bomService = Substitute.For<IBomService>();
bomService.GetDependencyGraph(3401, Arg.Any<int>()).Returns(GraphMocks.GetGraph());
... more mocks if needed ...
services.AddSingleton(bomService);
```

Next step is to pass down the mock `BomService` to the controller using a constructor which takes a `BomService` and execute the test:

```c#
public void BuildDependencyGraphTest()
{
    var bundle = GetBundle();
    var actual = bundle.Controller.BuildDependencyGraph(3401);
    JsonAssert.AreEqual(GraphMocks.GetGraph(), actual);
}
```


### 4. Running the Unit Test

To run the NUnit tests in Visual Studio the "NUnit Test Adapter" needs to be installed. This can be done by going to
`Tools` -> `Extensions and Updates` and finding the NUnit 3 Test Adapter (For current NUnit 3.x versions).

Once this is installed all the written and compiled tests can be seen and run from the Test Explorer. To open the Test Explorer go to `Test` -> `Windows` -> `Test Explorer`

### 5. Code Coverage

The code coverage can be run and viewed by going to `Test` -> `Analyze Code Coverage` -> `All Tests`

<br>

## Branching convention

Development work is done on `development`.


Feature request branches are created off `development`. Feature request branches are merged back to `development` using a Pull Request.


When sufficient work is done on `development`, a new release branch is created to contain commits relevant to that release. Release branches follow the [semver](https://semver.org/) model


Radar Servers:

- [DEV](https://radar-dev.orbit.corp.entsec.com/)
- [QA](https://radar-qa.orbit.corp.entsec.com/)
- [Production](https://radar.orbit.corp.entsec.com)

<br>

## Commit messages convention

You should write commit message using [best practise](https://chris.beams.io/posts/git-commit/).

Note that all commits from a PR should be squashed on merge.

## How to create a Pull Request

**Prerequisites**

Each PR must have an associated JIRA issue.

If your work does not have a relevant JIRA issue, create the issue through the [Contact Us](https://enterprisetools.atlassian.net/wiki/x/_gBFJw) page.

> For all non-trivial changes, we recommend agreeing on the feature/bug fix design with the Radar Team before beginning development. This design should be included in the JIRA issue and reviewed there also.

## How to submit feature request

**Summary of steps**

1. [Fork](https://help.github.com/en/articles/fork-a-repo) the radar-backend repository.
2. Clone your fork, create a local branch off `development`. Name the branch by the associated JIRA id. Example: `PDSBUIL-1234`
3. Commit to the new branch.
4. Add unit tests and ensure test coverage does not decrease.
5. Push the branch to your forked repo.
6. Create a PR from your repo to the radar-backend repo. Assign Radar team members to the PR.

Mandatory requirements:

- All new code is unit tested
- Code coverage does not fall below 80%


**PR checklist**

All PR names should be of the format `<JIRA issue id>: <Short PR summary>` i.e. preceed the PR name with the name of the associated JIRA ticket.

- **Tests:** Is the new code tested? Do the tests sufficiently test reasonable permutations/scenarios? Are there links to test results? Do all tests pass?
- **Related:** Ensure the changes relate to one related piece of work i.e. the original JIRA issue. Always use one PR to one JIRA issue. Apart from minor style/formatting changes, it should not include separate, unconnected pieces of work.
- **Requirements & Design:** Is it fulfilling the JIRA issue requirements (DoD) & does it implement the agreed feature design?
- **Well Commented:** Is it well commented?
- **Well Formatted:** Is it well formatted? Is it consistent with the radar-backend code styling?

# Build process

Radar backend builds are built in [Orbit](https://jenkins.orbit.corp.entsec.com/product/radar/job/Radar/job/Radar_Backend/).

Details in the [pipelines](./.orbit).

Deployments to the Radar servers are currently a manual process carried out by the Radar team (i.e. no CD available - yet).

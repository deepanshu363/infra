using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Output.Jenkins;

namespace RadarBackend.Mocks
{
    public class JenkinsMocks
    {
        public static JenkinsScript GetScript(int id = 3101) =>
            new JenkinsScript
            {
                Id = id,
                Name = $"test script name {id}",
                Script = $"test script body {id} with <%param1> and <%param2>",
            };

        public static IEnumerable<JenkinsScript> GetScripts() => [GetScript(3101), GetScript(3102)];

        public static JenkinsScriptDto GetScriptDto(int id = 3101) =>
            new JenkinsScriptDto
            {
                Name = $"test script name {id}",
                Parameters = new List<string> { "param1", "param2" },
            };

        public static IEnumerable<JenkinsScriptDto> GetScriptDtos() => [GetScriptDto(3101), GetScriptDto(3102)];

        public static JenkinsScriptRecord GetJenkinsScriptRecord(int id = 6201, int server_id = 1801, int script_id = 3101) =>
            new JenkinsScriptRecord
            {
                Id = id,
                ServerId = server_id,
                ScriptId = script_id,
            };

        public static JenkinsJobTokens GetTokens() =>
            new JenkinsJobTokens
            {
                AuthToken = "MOCK_TOKEN",
                BranchDiscoveryTrait = string.Empty,
                Disabled = "False",
                FolderScanTrigger = string.Empty,
                ForkPullRequestDiscoveryTrait = string.Empty,
                GithubApi = "http://example.com/MOCK_API",
                NoScmTriggerBranch = string.Empty,
                OriginPullRequestDiscoveryTrait = string.Empty,
                RepositoryName = "MOCK_REPO",
                RepositoryOwner = "MOCK_OWNER",
                RepositoryUrl = "http://example.com/MOCK_OWNER/MOCK_REPO",
                ScmExcludes = "MOCK_EXCLUDES",
                ScmIncludes = "MOCK_INCLUDES",
                ScriptPath = "MOCK_SCRIPT_PATH",
                BranchBuildStrategy = string.Empty,
                SshCredentialId = "MOCK_SSH_CRED",
                TagDiscoveryTrait = string.Empty,
                TokenCredentialId = "MOCK_TOKEN_CRED",
            };

        public static JenkinsWorkflow GetWorkflow(bool parameters)
        {
            var value = new List<JenkinsParameterDefinition>();
            if (parameters)
            {
                value.Add(new JenkinsParameterDefinition { name = "test parameter name" });
            }
            return new JenkinsWorkflow
            {
                url = "http://jenkins.example.com/",
                jobs = new List<JenkinsJob>
                {
                    new JenkinsJob { name = "master" },
                    new JenkinsJob { name = "develop" },
                },
                property = new List<JenkinsProperty>
                {
                    new JenkinsProperty { _class = "hudson.model.ParametersDefinitionProperty", parameterDefinitions = value },
                },
            };
        }

        public static JenkinsJobUrlAndParams GetJenkinsUrlAndParameters() =>
            new JenkinsJobUrlAndParams
            {
                url = "test url",
                parameters = new List<JenkinsParameterDefinition>
                {
                    new JenkinsParameterDefinition
                    {
                        name = "test parameter",
                        defaultParameterValue = new JenkinsDefaultParameters { value = "test default" },
                        _class = "string",
                        type = "test type",
                        choices = new List<string>(),
                        description = "test description",
                    },
                },
            };

        public static JenkinsJobUrlAndParamsDto GetJenkinsUrlAndParametersDto() =>
            new JenkinsJobUrlAndParamsDto
            {
                url = "test url",
                parameters = new List<JenkinsParameterDefinitionDto>
                {
                    new JenkinsParameterDefinitionDto
                    {
                        _class = "string",
                        name = "test parameter",
                        type = "test type",
                        choices = new List<string>(),
                        description = "test description",
                        @default = "test default",
                    },
                },
            };
    }
}

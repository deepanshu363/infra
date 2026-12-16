using NSubstitute;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl.JobConfig;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig
{
    public class JobConfigHelperTest
    {
        private class TestBundle
        {
            public required IFileUtils FileUtils { get; set; }
            public required JobConfigHelper Helper { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var fileUtils = Dependencies.GetInstance<IFileUtils>();
            return new TestBundle { FileUtils = fileUtils, Helper = new JobConfigHelper(fileUtils) };
        }

        [Test]
        public void ShouldLoadXmlForGithub()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath { ScmProvider = "GITHUB" };
            var result = bundle.Helper.LoadXml(path);
            Assert.AreEqual("MOCK_XML", result);
        }

        [Test]
        public void ShouldLoadXmlForGitPipeline()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath { ScmProvider = "GIT", Type = "PIPELINE" };
            var result = bundle.Helper.LoadXml(path);
            Assert.AreEqual("MOCK_XML", result);
        }

        [Test]
        public void ShouldLoadXmlForGitMultiBranch()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath { ScmProvider = "GIT", Type = "MB PIPELINE" };
            var result = bundle.Helper.LoadXml(path);
            Assert.AreEqual("MOCK_XML", result);
        }

        [Test]
        public void ShouldGetTokens()
        {
            var bundle = GetBundle();
            var path = new JenkinsPath
            {
                Active = true,
                RemoteAuthToken = "MOCK_TOKEN",
                RepoName = "MOCK_REPO",
                RepoOwner = "MOCK_OWNER",
                ScmExcludes = "MOCK_EXCLUDES",
                ScmIncludes = "MOCK_INCLUDES",
                ScmScriptPath = "MOCK_SCRIPT_PATH",
            };
            var instance = new GithubInstance
            {
                Api = "{0}/MOCK_API",
                Domain = "http://example.com",
                CloneUrl = "{0}/{1}/{2}",
                SshCredentialId = "MOCK_SSH_CRED",
                TokenCredentialId = "MOCK_TOKEN_CRED",
            };
            var result = bundle.Helper.GetTokens(path, instance);
            JsonAssert.AreEqual(JenkinsMocks.GetTokens(), result);
        }

        [Test]
        public void ShouldApplyTraits()
        {
            var bundle = GetBundle();
            var tokens = JenkinsMocks.GetTokens();
            var path = new JenkinsPath { JobName = "test job name" };
            var instance = GithubMocks.GetInstance();
            var traits = new List<IJobConfigTrait> { Substitute.For<IJobConfigTrait>(), Substitute.For<IJobConfigTrait>() };
            bundle.Helper.ApplyTraits(traits, tokens, path, instance);
            traits[0].Received().Apply(tokens, path, instance);
            traits[1].Received().Apply(tokens, path, instance);
        }

        [Test]
        public void ShouldReplaceTokens()
        {
            var bundle = GetBundle();
            var xml = "<excludes>%ScmExcludes%</excludes><includes>%ScmIncludes%</includes>";
            var actual = bundle.Helper.ReplaceTokens(xml, JenkinsMocks.GetTokens());
            Assert.AreEqual("<excludes>MOCK_EXCLUDES</excludes><includes>MOCK_INCLUDES</includes>", actual);
        }
    }
}

using NSubstitute;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl.JobConfig;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig
{
    public class JobConfigBuilderTest
    {
        [Test]
        public void ShouldBuildConfigFile()
        {
            var path = new JenkinsPath();
            var instance = GithubMocks.GetInstance();
            var tokens = new JenkinsJobTokens();
            var traits = Substitute.For<IJobConfigTraits>();
            var helper = Substitute.For<IJobConfigHelper>();
            helper.LoadXml(path).Returns("MOCK_XML");
            helper.GetTokens(path, instance).Returns(tokens);
            helper.ApplyTraits(traits.Get(), tokens, path, instance);
            helper.ReplaceTokens("MOCK_XML", tokens).Returns("MOCK_RESULT");
            var builder = new JobConfigBuilder(helper, traits);
            var actual = builder.Build(path, instance);
            Assert.AreEqual("MOCK_RESULT", actual);
        }
    }
}

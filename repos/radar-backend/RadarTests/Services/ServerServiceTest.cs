using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ServerServiceTest
    {
        private class TestBundle
        {
            public required IProductService ProductService { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IServerRepository Repository { get; set; }
            public required ServerService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var productService = Dependencies.GetInstance<IProductService>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var repo = Dependencies.GetInstance<IServerRepository>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                ProductService = productService,
                JenkinsService = jenkinsService,
                Repository = repo,
                Service = new ServerService(productService, jenkinsService, repo, timeProvider),
            };
        }

        #region Unit tests for RunScript

        [Test]
        public void RunScriptProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.RunScript("test script name 3101", ServerMocks.GetServerScriptParameters(), 0)
            );
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void RunScriptScriptNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Service.RunScript("invalid", ServerMocks.GetServerScriptParameters(), 1501)
            );
            Assert.AreEqual("The script with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void RunScriptInvalidScriptParametersTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.RunScript("test script name 3102", new Dictionary<string, string>(), 1501)
            );
            Assert.AreEqual("Invalid script parameters.", ex.Message);
        }

        [Test]
        public void RunScriptInvalidServerStatus()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Service.RunScript("test script name 3101", ServerMocks.GetServerScriptParameters(), 1503)
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }
        #endregion

        #region Unit Tests for CreateNewJenkinsScriptRecord
        [Test]
        public void CreateNewJenkinsScriptRecordSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.CreateNewJenkinsScriptRecord(1801, 3101);
            bundle.Repository.Received().CreateNewJenkinsScriptRecord(Arg.Any<JenkinsScriptRecord>());
        }
        #endregion

        #region Unit Tests for GetScriptByName
        [Test]
        public void GetScriptByNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetScriptByName("test script name 3101");
            JsonAssert.AreEqual(JenkinsMocks.GetScript(3101), actual);
        }
        #endregion

        #region Unit Tests for GetAllScripts
        [Test]
        public void GetAllScriptsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetAllScripts();
            JsonAssert.AreEqual(JenkinsMocks.GetScripts(), actual);
        }
        #endregion

        #region Unit Test for GetScriptParameters
        [Test]
        public void GetScriptParametersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetScriptParameters("test script with multiple parameters <%param1>, <%param1> and <%param2>");
            Assert.AreEqual(new List<string> { "param1", "param2" }, actual);
        }

        #endregion

        #region Unit Tests for ReplacePlaceholders
        [Test]
        public void ReplacePlaceholdersTest()
        {
            var parameterList = new List<string>() { "parameter" };
            var parameterDict = new Dictionary<string, string> { { "parameter", "parameterInserted" } };
            var bundle = GetBundle();
            var actual = bundle.Service.ReplacePlaceholders("test script with <%parameter>", parameterList, parameterDict);
            Assert.AreEqual("test script with parameterInserted", actual);
        }
        #endregion

        #region Unit Test for TryCatchScriptWrapper
        [Test]
        public void TryCatchScriptWrapperTest()
        {
            var bundle = GetBundle();
            string actual = bundle.Service.TryCatchScriptWrapper("test script name 3109");
            Assert.IsTrue(actual.Contains("try") && actual.Contains("catch"));
        }
        #endregion
    }
}

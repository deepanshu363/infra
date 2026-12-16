using System.Collections;
using System.Reflection.Metadata;
using System.Text.RegularExpressions;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Primitives;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;

namespace RadarTests.Libraries
{
    public class BackendHelperTest
    {
        private class TestBundle
        {
            public required IAuthenticationConfiguration AuthenticationConfiguration { get; set; }
            public required IApiUtils ApiUtils { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IHttpContextAccessor HttpContextAccessor { get; set; }
            public required ITaxonomyConfiguration TaxonomyConfiguration { get; set; }
            public required BackendHelper Helper { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var authenticationConfiguration = Dependencies.GetInstance<IAuthenticationConfiguration>();
            var apiUtils = Dependencies.GetInstance<IApiUtils>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var httpContextAccessor = Dependencies.GetInstance<IHttpContextAccessor>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            var taxonomyConfiguration = Dependencies.GetInstance<ITaxonomyConfiguration>();
            return new TestBundle
            {
                AuthenticationConfiguration = authenticationConfiguration,
                ApiUtils = apiUtils,
                RadarConfiguration = radarConfiguration,
                HttpContextAccessor = httpContextAccessor,
                TaxonomyConfiguration = taxonomyConfiguration,
                Helper = new BackendHelper(
                    authenticationConfiguration,
                    apiUtils,
                    httpContextAccessor,
                    radarConfiguration,
                    taxonomyConfiguration,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for GenerateBuildInfoAsString

        [Test]
        public void GenerateBuildInfoAsStringSuccess()
        {
            var bundle = GetBundle();
            var expected =
                "\n\nBuild Details:"
                + "\nProduct: TestProduct"
                + "\nComponent: TestComment"
                + "\nComponent Version: TestComponentVersion"
                + "\nBuild Number: 200"
                + "\nURL: TestUrl";
            var actual = bundle.Helper.GenerateBuildInfoAsString(
                new BuildRecordModel
                {
                    BuildSystemNumber = 1,
                    Product = "TestProduct",
                    Component = "TestComment",
                    ComponentVersion = "TestComponentVersion",
                    BuildNumber = 200,
                    URL = "TestUrl",
                    BuildMilestone = "build passed",
                }
            );
            Assert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for CheckForValidTestResult

        [Test]
        public void CheckForValidTestResultPassed()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidTestResult("passed");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidTestResultFailed()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidTestResult("failed");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidTestResultPending()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidTestResult("pending");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidTestResultInvalid()
        {
            var bundle = GetBundle();
            bool actual = bundle.Helper.CheckForValidTestResult("invalid");
            Assert.IsFalse(actual);
        }

        #endregion

        #region Unit Tests for CheckForValidArchitectureValue

        [Test]
        public void CheckForValidArchitectureValueX86()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidArchitectureValue("x86");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidArchitectureValueX64()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidArchitectureValue("x64");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidArchitectureValueInvalid()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.CheckForValidArchitectureValue("Invalid");
            Assert.IsFalse(actual);
        }

        #endregion

        #region Unit Tests for GetTimestamp

        [Test]
        public void GetTimestamp()
        {
            var bundle = GetBundle();
            var expected = "2017-01-01 01:00";
            var param = DateTime.Parse("2017-01-01 01:00");
            var actual = bundle.Helper.GetTimestamp(param);
            Assert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for validateAgainstTaxonomyNameRegEx

        [Test]
        public void ValidateAgainstTaxonomyNameRegExSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.validateAgainstTaxonomyNameRegEx("test");
            Assert.AreEqual(string.Empty, actual);
        }

        [Test]
        public void ValidateAgainstTaxonomyNameRegExInvalid()
        {
            var bundle = GetBundle();
            bundle.TaxonomyConfiguration.NamesRegEx.Returns("^A");
            var actual = bundle.Helper.validateAgainstTaxonomyNameRegEx("test");
            Assert.IsFalse(string.IsNullOrEmpty(actual));
        }

        #endregion

        #region Unit Tests for validateAgainstTaxonomyOwnerNameRegEx

        [Test]
        public void ValidateAgainstTaxonomyOwnerNameRegExSuccess()
        {
            var bundle = GetBundle();
            bundle.TaxonomyConfiguration.OwnersNamesRegEx.Returns(".");
            var actual = bundle.Helper.validateAgainstTaxonomyOwnerNameRegEx("test");
            Assert.IsEmpty(actual);
        }

        [Test]
        public void ValidateAgainstTaxonomyOwnerNameRegExInvalid()
        {
            var bundle = GetBundle();
            bundle.TaxonomyConfiguration.OwnersNamesRegEx.Returns("^A");
            var actual = bundle.Helper.validateAgainstTaxonomyOwnerNameRegEx("test");
            Assert.IsFalse(string.IsNullOrEmpty(actual));
        }

        #endregion

        #region Unit Tests for validateAgainstTaxonomyVersionRegEx

        [Test]
        public void ValidateAgainstTaxonomyVersionRegExSuccess()
        {
            var bundle = GetBundle();
            bundle.TaxonomyConfiguration.VersionsRegEx.Returns(".");
            var actual = bundle.Helper.validateAgainstTaxonomyVersionRegEx("test");
            Assert.IsEmpty(actual);
        }

        [Test]
        public void ValidateAgainstTaxonomyVersionRegExInvalid()
        {
            var bundle = GetBundle();
            bundle.TaxonomyConfiguration.VersionsRegEx.Returns("^A");
            var actual = bundle.Helper.validateAgainstTaxonomyVersionRegEx("test");
            Assert.AreEqual("Only the following characters are allowed: alphanumeric, space, -, _, .", actual);
        }

        #endregion

        #region Unit Tests for validateAgainstSCMValuesRegEx

        [Test]
        public void ValidateAgainstSCMValuesRegExSuccess()
        {
            var bundle = GetBundle();
            bundle.RadarConfiguration.SCMValuesRegEx.Returns(".");
            var actual = bundle.Helper.validateAgainstSCMValuesRegEx("test");
            Assert.IsEmpty(actual);
        }

        [Test]
        public void ValidateAgainstSCMValuesRegExInvalid()
        {
            var bundle = GetBundle();
            bundle.RadarConfiguration.SCMValuesRegEx.Returns("^A");
            var actual = bundle.Helper.validateAgainstSCMValuesRegEx("test");
            Assert.AreEqual("Only the following characters are allowed: alphanumeric, space, -, _, @, :, /, .", actual);
        }

        #endregion

        #region Unit Test for getActionString

        [Test]
        public void GetActionString()
        {
            var bundle = GetBundle();
            var expected = "16,TriggerWhiteListing";
            bundle.RadarConfiguration.MileStoneChangeAction.Returns(x => "16,TriggerWhiteListing");
            var actual = bundle.Helper.getActionString();
            Assert.AreEqual(expected, actual);
        }
        #endregion

        #region Unit Tests for SearchForRepoForOwner
        [Test]
        public void SearchForRepoForOwnerSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.SearchForRepoForOwner("test owner", "test repo", GithubMocks.GetInstance());
            Assert.IsEmpty(actual);
        }

        [Test]
        public void SearchForRepoForOwnerRepoIsFork()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.SearchForRepoForOwner("test owner", "test fork", GithubMocks.GetInstance());
            Assert.AreEqual("Due to current limitations of GitHub Jenkins plugins, forked repositories are not supported.", actual);
        }

        [Test]
        public void SearchForRepoForOwnerInvalidOwner()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.SearchForRepoForOwner("invalid", "test repo", GithubMocks.GetInstance());
            Assert.AreEqual("'invalid' does not own a repository named 'test repo'.", actual);
        }

        [Test]
        public void SearchForRepoForOwnerRepoIsInvalidForOwner()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.SearchForRepoForOwner("test owner", "invalid", GithubMocks.GetInstance());
            Assert.AreEqual("'test owner' is not a valid GitHub user or organisation.", actual);
        }

        [Test]
        public void SearchForRepoForOwnerGitHubOwnerException()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.SearchForRepoForOwner("invalid", "invalid", GithubMocks.GetInstance());
            Assert.AreEqual("oops", actual);
        }

        #endregion

        #region Unit Tests for IsNotNullOrEqual
        [Test]
        public void IsNotNullOrEqualSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.IsNotNullOrEqual("test", "test1");
            Assert.IsTrue(actual);
        }

        [Test]
        public void IsNotNullOrEqualFailEqual()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.IsNotNullOrEqual("test", "test");
            Assert.IsFalse(actual);
        }

        [Test]
        public void IsNotNullOrEqualFailBothNull()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.IsNotNullOrEqual(null, null);
            Assert.IsFalse(actual);
        }

        [Test]
        public void IsNotNullOrEqualFailoldNull()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.IsNotNullOrEqual(null, "test");
            Assert.IsTrue(actual);
        }

        [Test]
        public void IsNotNullOrEqualFailNewNull()
        {
            var bundle = GetBundle();
            var actual = bundle.Helper.IsNotNullOrEqual("test", null);
            Assert.IsFalse(actual);
        }

        #endregion

        #region Unit tests for getRandomString

        [Test]
        public void TestGetRandomStringSuccess()
        {
            var bundle = GetBundle();
            var response = bundle.Helper.GetRandomString();
            var regex = new Regex(@"^[a-zA-Z0-9]*$");
            var match = regex.Match(response);
            Assert.AreEqual(match.Value, response);
            Assert.AreEqual(20, response.Length);
        }

        #endregion

        #region Unit tests for getGuid

        [Test]
        public void TestGetGuidSuccess()
        {
            var bundle = GetBundle();
            var response = bundle.Helper.getGuid();
            Assert.AreEqual(36, response.Length);
        }

        #endregion

        #region Unit tests for GetNormalisedArtifactFileshare

        [Test, TestCaseSource(typeof(ArtifactFileshareTestCases))]
        public void TestGetNormalisedArtifactFileshare(BuildArtifactFileshareModel model, BuildArtifactFileshare expected)
        {
            var bundle = GetBundle();
            var result = bundle.Helper.GetNormalisedArtifactFileshare(model, 1);
            Assert.AreEqual(expected.Server, result.Server);
            Assert.AreEqual(expected.RelativePath, result.RelativePath);
        }

        private class ArtifactFileshareTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[]
                {
                    new BuildArtifactFileshareModel { Server = "some.server.com", RelativePath = "some/path" },
                    new BuildArtifactFileshare { Server = "some.server.com", RelativePath = "some\\path" },
                };
                yield return new object[]
                {
                    new BuildArtifactFileshareModel
                    {
                        Server = "\\//\\//\\some.server.com\\//\\//",
                        RelativePath = "\\\\\\\\\\some//\\//path///",
                    },
                    new BuildArtifactFileshare { Server = "some.server.com", RelativePath = "some\\path" },
                };
                yield return new object[]
                {
                    new BuildArtifactFileshareModel
                    {
                        Server = "\\//\\//\\some.server.com\\//\\//with//extra//path////////",
                        RelativePath = "\\\\..\\\\\\some//\\//path///",
                    },
                    new BuildArtifactFileshare { Server = "some.server.com\\with\\extra\\path", RelativePath = "..\\some\\path" },
                };
            }
        }

        #endregion

        #region Unit tests for GetParameter

        [Test]
        public void GetParameterKeyExistsButValueIsEmpty()
        {
            var bundle = GetBundle();
            bundle.HttpContextAccessor.HttpContext!.Request.Form = new FormCollection(
                new Dictionary<string, StringValues> { { "RelayState", new StringValues("") } }
            );
            var result = bundle.Helper.GetParameter("RelayState");
            Assert.IsEmpty(result);
        }

        [Test]
        public void GetParameterRequestIsMissing()
        {
            var bundle = GetBundle();
            bundle.HttpContextAccessor.HttpContext.Returns((HttpContext?)null);
            var ex = Assert.Throws<InvalidOperationException>(() => bundle.Helper.GetParameter("RelayState"));
            Assert.AreEqual("The http request object is not available.", ex.Message);
        }

        [Test]
        public void GetParameterKeyIsMissing()
        {
            var bundle = GetBundle();
            bundle.HttpContextAccessor.HttpContext!.Request.Form = new FormCollection(
                new Dictionary<string, StringValues> { { "RelayState", new StringValues("") } }
            );
            var ex = Assert.Throws<BadRequestException>(() => bundle.Helper.GetParameter("OtherInvalidKey"));
            Assert.AreEqual("The query parameter 'OtherInvalidKey' is missing.", ex.Message);
        }

        #endregion
    }
}

using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    class BuildConfigurationServiceTest
    {
        private class TestBundle
        {
            public required IBuildConfigurationRepository Repository { get; set; }
            public required BuildConfigurationService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repository = Dependencies.GetInstance<IBuildConfigurationRepository>();
            return new TestBundle { Repository = repository, Service = new BuildConfigurationService(repository) };
        }

        #region Unit Tests for GetGroups

        [Test]
        public void GetGroupsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroups();
            JsonAssert.AreEqual(BuildConfigurationMocks.GetGroupDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetValuesForGroupTest

        [Test]
        public void GetValuesForGroupTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetValuesForGroup("test group name 4101");
            JsonAssert.AreEqual(BuildConfigurationMocks.GetValuesDictionary(), actual);
        }

        #endregion

        #region Unit Tests for GetValue

        [Test]
        public void GetValueTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetValue("test value key 4201");
            JsonAssert.AreEqual(BuildConfigurationMocks.GetValue(), actual);
        }

        #endregion

        #region Unit Tests for GroupExists

        [Test]
        public void GroupExists()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GroupExists("test group name 4101");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for CreateGroup
        [Test]
        public void CreateGroup()
        {
            var bundle = GetBundle();
            bundle.Service.CreateGroup("test name", "test description");
            bundle.Repository.Received().CreateGroup("test name", "test description");
        }

        #endregion

        #region Unit Tests for UpdateGroup
        [Test]
        public void UpdateGroup()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateGroup("test name", "test new name", "test description");
            bundle.Repository.Received().UpdateGroup("test name", "test new name", "test description");
        }
        #endregion

        #region Unit Tests for DeleteGroup
        [Test]
        public void DeleteGroup()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteGroup("test name");
            bundle.Repository.Received().DeleteGroup("test name");
        }
        #endregion

        #region Unit Tests for CreateValue
        [Test]
        public void CreateValue()
        {
            var bundle = GetBundle();
            bundle.Service.CreateValue("test key", "test value", "test description");
            bundle.Repository.Received().CreateValue("test key", "test value", "test description");
        }
        #endregion

        #region Unit Tests for UpdateValue
        [Test]
        public void UpdateValue()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateValue("test key", "test value", "test new key", "test description");
            bundle.Repository.Received().UpdateValue("test key", "test value", "test new key", "test description");
        }
        #endregion

        #region Unit Tests for DeleteValue
        [Test]
        public void DeleteValue()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteValue("test key");
            bundle.Repository.Received().DeleteValue("test key");
        }
        #endregion

        #region Unit Tests for ValueExists

        [Test]
        public void ValueExists()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValueExists("test value key 4201");
            Assert.IsTrue(actual);
        }
        #endregion

        #region Unit Tests for GetGroupByName

        [Test]
        public void GetGroupByName()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetGroupByName("test group name 4101");
            JsonAssert.AreEqual(BuildConfigurationMocks.GetGroup(), actual);
        }
        #endregion

        #region Unit Tests for GetValues

        [Test]
        public void GetValuesTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetValues();
            JsonAssert.AreEqual(BuildConfigurationMocks.GetValueDtos(), actual);
        }
        #endregion

        #region Unit Tests for AddValueToGroup

        [Test]
        public void AddValueToGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.AddValueToGroup(1, 2);
            bundle.Repository.Received().AddValueToGroup(1, 2);
        }
        #endregion

        #region Unit Tests for RemoveValueFromGroup

        [Test]
        public void RemoveValueFromGroupTest()
        {
            var bundle = GetBundle();
            bundle.Service.RemoveValueFromGroup(1, 2);
            bundle.Repository.Received().RemoveValueFromGroup(1, 2);
        }
        #endregion

        #region Unit Tests for ValidateConfigurationGroup

        [Test]
        public void ValidateConfigurationGroupNameIsTooLongTest()
        {
            var bundle = GetBundle();
            var name = "123456789012345678901234567890123456789012345678901";
            var actual = bundle.Service.ValidateConfigurationGroup(name, "test description");
            Assert.AreEqual("The group name must be minimum 1 character and maximum 50 characters long", actual);
        }

        [Test]
        public void ValidateConfigurationGroupDescriptionIsTooLongTest()
        {
            var bundle = GetBundle();
            var description = "12345678901234567890123456789012345678901234567890" + "123456789012345678901234567890123456789012345678901";
            var actual = bundle.Service.ValidateConfigurationGroup("test", description);
            Assert.AreEqual("The description must be minimum 1 character and maximum 100 characters long", actual);
        }

        [Test]
        public void ValidateConfigurationGroupInvalidCharactersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValidateConfigurationGroup("!@#$", "test description");
            Assert.AreEqual("Only the following characters are allowed for the group name: alphanumeric, - and _", actual);
        }

        [Test]
        public void ValidateConfigurationGroupSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValidateConfigurationGroup("test", "test description");
            Assert.IsEmpty(actual);
        }

        #endregion

        #region Unit Tests for ValidateConfigurationValue

        [Test]
        public void ValidateConfigurationValueKeyIsTooLongTest()
        {
            var bundle = GetBundle();
            var key = "123456789012345678901234567890123456789012345678901";
            var actual = bundle.Service.ValidateConfigurationValue(key, "test", "test description");
            Assert.AreEqual("The key must be minimum 1 character and maximum 50 characters long", actual);
        }

        [Test]
        public void ValidateConfigurationValueValueIsTooLongTest()
        {
            var bundle = GetBundle();
            var value = new string('0', 1001);
            var actual = bundle.Service.ValidateConfigurationValue("test", value, "test description");
            Assert.AreEqual("The value must be maximum 1000 characters long", actual);
        }

        [Test]
        public void ValidateConfigurationValueDescriptionIsTooLongTest()
        {
            var bundle = GetBundle();
            var description = "12345678901234567890123456789012345678901234567890" + "123456789012345678901234567890123456789012345678901";
            var actual = bundle.Service.ValidateConfigurationValue("test", "test", description);
            Assert.AreEqual("The description must be minimum 1 character and maximum 100 characters long", actual);
        }

        [Test]
        public void ValidateConfigurationValueInvalidCharactersTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValidateConfigurationValue("!@#$%", "test", "test description");
            Assert.AreEqual("Only the following characters are allowed for the key: alphanumeric, - and _", actual);
        }

        [Test]
        public void ValidateConfigurationValueSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValidateConfigurationValue("test", "test", "test");
            Assert.IsEmpty(actual);
        }

        #endregion
    }
}

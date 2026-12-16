using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Output.BuildConfiguration;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class BuildConfigurationControllerTest
    {
        private class TestBundle
        {
            public required IBuildConfigurationService Service { get; set; }
            public required BuildConfigurationController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<IBuildConfigurationService>();
            return new TestBundle { Service = service, Controller = new BuildConfigurationController(service) };
        }

        #region Unit Tests for GetGroups [GET]

        [Test]
        public void GetGroupsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetGroups();
            JsonAssert.AreEqual(BuildConfigurationMocks.GetGroupDtos(), actual);
        }
        #endregion

        #region Unit Tests for GetValuesForGroup [GET]

        [Test]
        public void GetValuesForGroupSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetValuesForGroup("test group name 4101");
            JsonAssert.AreEqual(BuildConfigurationMocks.GetValuesDictionary(), actual);
        }

        [Test]
        public void GetValuesForGroupNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetValuesForGroup("invalid"));
            Assert.AreEqual("Group 'invalid' not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetValue [GET]

        [Test]
        public void GetValueSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetValue("test value key 4201");
            Assert.AreEqual("test value 4201", actual);
        }

        [Test]
        public void GetValueNotFoundException()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetValue("invalid"));
            Assert.AreEqual("Value with key 'invalid' not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for CreateGroup [POST]

        [Test]
        public void CreateGroupSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.CreateGroup(BuildConfigurationMocks.GetGroupModel(0));
            bundle.Service.Received().CreateGroup("test group name 0", "test group description 0");
        }

        [Test]
        public void CreateGroupAlreadyExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CreateGroup(BuildConfigurationMocks.GetGroupModel()));
            Assert.AreEqual("Group 'test group name 4101' already exists.", ex.Message);
        }

        [Test]
        public void CreateGroupValidationErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CreateGroup(BuildConfigurationMocks.GetGroupModel(4102)));
            Assert.AreEqual("oops", ex.Message);
        }
        #endregion

        #region Unit Tests for UpdateGroup [POST]
        [Test]
        public void UpdateGroupSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.UpdateGroup(BuildConfigurationMocks.GetGroupModel());
            bundle.Service.Received().UpdateGroup("test group name 4101", "test_group_new_name_4101", "test group description 4101");
        }

        [Test]
        public void UpdateGroupValidationErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.UpdateGroup(BuildConfigurationMocks.GetGroupModel(4103)));
            Assert.AreEqual("oops", ex.Message);
        }

        [Test]
        public void UpdateGroupDoesntExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateGroup(BuildConfigurationMocks.GetGroupModel(0)));
            Assert.AreEqual("Group 'test group name 0' not found.", ex.Message);
        }

        [Test]
        public void UpdateGroupAlreadyExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateGroup(BuildConfigurationMocks.GetGroupModel(4102, "new_name"))
            );
            Assert.AreEqual("Group 'new_name' already exists.", ex.Message);
        }
        #endregion

        #region Unit Tests for DeleteGroup [POST]
        [Test]
        public void DeleteGroupTest()
        {
            var bundle = GetBundle();
            bundle.Controller.DeleteGroup(new DeleteByNameModel { Name = "test group name 4101" });
            bundle.Service.Received().DeleteGroup("test group name 4101");
        }

        [Test]
        public void DeleteGroupNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteGroup(new DeleteByNameModel { Name = "invalid" }));
            Assert.AreEqual("Group 'invalid' not found.", ex.Message);
        }
        #endregion

        #region Unit Tests for CreateValue [POST]
        [Test]
        public void CreateValueSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.CreateValue(BuildConfigurationMocks.GetValueModel(4203));
            bundle.Service.Received().CreateValue("test value key 4203", "test value 4203", "test value description 4203");
        }

        [Test]
        public void CreateValueValidationErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CreateValue(BuildConfigurationMocks.GetValueModel(4204)));
            Assert.AreEqual("oops", ex.Message);
        }

        [Test]
        public void CreateValueAlreadyExistsFailTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CreateValue(BuildConfigurationMocks.GetValueModel()));
            Assert.AreEqual("Value to create already exists.", ex.Message);
        }
        #endregion

        #region Unit Tests for UpdateValue [POST]
        [Test]
        public void UpdateValueSuccessTestWithKey()
        {
            var bundle = GetBundle();
            bundle.Controller.UpdateValue(BuildConfigurationMocks.GetValueModel());
            bundle
                .Service.Received()
                .UpdateValue("test value key 4201", "test value 4201", "test value new key 4201", "test value description 4201");
        }

        [Test]
        public void UpdateValueValidationErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.UpdateValue(BuildConfigurationMocks.GetValueModel(4202)));
            Assert.AreEqual("oops", ex.Message);
        }

        [Test]
        public void UpdateValueNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateValue(BuildConfigurationMocks.GetValueModel(4203)));
            Assert.AreEqual("Value with key 'test value key 4203' not found.", ex.Message);
        }

        [Test]
        public void UpdateValueAlreadyExistTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateValue(BuildConfigurationMocks.GetValueModel(4202, "new_key"))
            );
            Assert.AreEqual("Key 'new_key' already exists.", ex.Message);
        }
        #endregion

        #region Unit Tests for DeleteValue[POST]
        [Test]
        public void DeleteValueSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.ValueExists("test key").Returns(true);
            bundle.Controller.DeleteValue(new DeleteByKeyModel { Key = "test key" });
            bundle.Service.Received().DeleteValue("test key");
        }

        [Test]
        public void DeleteValueNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.DeleteValue(new DeleteByKeyModel { Key = "test key" }));
            Assert.AreEqual("Value with key 'test key' not found.", ex.Message);
        }
        #endregion

        #region Unit Tests for GetValues [GET]

        [Test]
        public void GetValuesSuccessTest()
        {
            var bundle = GetBundle();
            var values = new List<BuildConfigurationValueDto>
            {
                new BuildConfigurationValueDto { Key = "test key", Description = "test description" },
            };
            bundle.Service.GetValues().Returns(values);
            var actual = bundle.Controller.GetValues();
            JsonAssert.AreEqual(values, actual);
        }

        #endregion

        #region Unit Tests for AddValueToGroup [POST]

        [Test]
        public void AddValueToGroupNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.AddValueToGroup(BuildConfigurationMocks.GetGroupValueModel(4201, 0))
            );
            Assert.AreEqual("Group 'test group name 0' not found.", ex.Message);
        }

        [Test]
        public void AddValueToGroupValueNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.AddValueToGroup(BuildConfigurationMocks.GetGroupValueModel(0))
            );
            Assert.AreEqual("Value with key 'test value key 0' not found.", ex.Message);
        }

        [Test]
        public void AddValueToGroupAlreadyInGroupTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.AddValueToGroup(BuildConfigurationMocks.GetGroupValueModel())
            );
            Assert.AreEqual("Value with key 'test value key 4201' already belongs to group 'test group name 4101'.", ex.Message);
        }

        [Test]
        public void AddValueToGroupSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.AddValueToGroup(BuildConfigurationMocks.GetGroupValueModel(4202, 4102));
            bundle.Service.Received().AddValueToGroup(4202, 4102);
        }

        #endregion

        #region Unit Tests for RemoveValueFromGroup [POST]

        [Test]
        public void RemoveValueFromGroupNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.RemoveValueFromGroup(BuildConfigurationMocks.GetGroupValueModel(4201, 0))
            );
            Assert.AreEqual("Group 'test group name 0' not found.", ex.Message);
        }

        [Test]
        public void RemoveValueFromGroupValueNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.RemoveValueFromGroup(BuildConfigurationMocks.GetGroupValueModel(0))
            );
            Assert.AreEqual("Value with key 'test value key 0' not found.", ex.Message);
        }

        [Test]
        public void RemoveValueFromGroupNotInGroupTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.RemoveValueFromGroup(BuildConfigurationMocks.GetGroupValueModel(4202, 4102))
            );
            Assert.AreEqual("Value with key 'test value key 4202' does not belong to group 'test group name 4102'.", ex.Message);
        }

        [Test]
        public void RemoveValueFromGroupSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.RemoveValueFromGroup(BuildConfigurationMocks.GetGroupValueModel(4201, 4101));
            bundle.Service.Received().RemoveValueFromGroup(4201, 4101);
        }

        #endregion
    }
}

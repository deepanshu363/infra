using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ComponentControllerTest
    {
        #region Tests
        private class TestBundle()
        {
            public required IBackendHelper BackendHelper { get; set; }
            public required ILogger<ComponentController> Logger { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required IProductService ProductService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IBuildService BuildService { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required INotificationService NotificationService { get; set; }
            public required ComponentController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var logger = Dependencies.GetInstance<ILogger<ComponentController>>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var notificationService = Dependencies.GetInstance<INotificationService>();

            return new TestBundle()
            {
                BackendHelper = backendHelper,
                Logger = logger,
                TimeProvider = timeProvider,
                ComponentService = componentService,
                ProductService = productService,
                BuildService = buildService,
                ClaimHandler = claimHandler,
                JenkinsService = jenkinsService,
                NotificationService = notificationService,
                Controller = new ComponentController(
                    backendHelper,
                    claimHandler,
                    logger,
                    timeProvider,
                    buildService,
                    componentService,
                    jenkinsService,
                    productService,
                    notificationService
                ),
            };
        }

        #region Unit Tests for CreateConfig

        [Test]
        public void CreateComponentSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CreateConfig(ComponentMocks.GetCreateComponentModel(1705, 1501));
            JsonAssert.AreEqual(new IdDto { Id = 1605 }, actual);
        }

        [Test]
        public void CreateComponentProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.CreateConfig(ComponentMocks.GetCreateComponentModel(1701, 1505))
            );
            Assert.AreEqual("The product with id '1505' was not found.", ex.Message);
        }

        [Test]
        public void CreateComponentShortNameExistsTest()
        {
            var bundle = GetBundle();
            var config = ComponentMocks.GetComponentConfig(1601);
            config.ShortName = "test_component_short_name_1701";
            bundle.ComponentService.getComponentConfigByProductIdAndName(1501, "test_component_short_name_1701").Returns(config);
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.CreateConfig(ComponentMocks.GetCreateComponentModel(1701, 1501))
            );
            Assert.AreEqual($"The component with short name 'test_component_short_name_1701' already exists.", ex.Message);
        }

        [Test]
        public void CreateComponentLongNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.CreateConfig(ComponentMocks.GetCreateComponentModel(1708, 1501))
            );
            Assert.AreEqual($"The component with long name 'test_component_long_name_1708' already exists.", ex.Message);
        }

        [Test]
        public void CreateComponentValidationFailedTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.CreateConfig(ComponentMocks.GetCreateComponentModel(1706, 1501))
            );
            Assert.AreEqual("Short name is incorrect. oops", ex.Message);
        }

        #endregion

        #region Unit Tests for GetComponentsByProductId

        [Test]
        public void GetComponentsByProductIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetComponentsByProductId(1501);
            JsonAssert.AreEqual(ComponentMocks.GetComponentDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetAllComponentNames

        [Test]
        public void GetAllComponentNamesSuccessTest()
        {
            var bundle = GetBundle();
            object actual = bundle.Controller.GetAllComponentNames();
            JsonAssert.AreEqual(ComponentMocks.GetComponentNameDtos(), actual);
        }

        #endregion

        #region Unit Tests for UpdateConfig

        [Test]
        public void UpdateComponentNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1605)));
            Assert.AreEqual("The component config with id '1605' was not found.", ex.Message);
        }

        [Test]
        public void UpdateComponentInvalidServerStatus()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1603))
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void UpdateComponentValidationFailed()
        {
            var bundle = GetBundle();
            bundle.BackendHelper.validateAgainstTaxonomyNameRegEx(Arg.Any<string>()).Returns("oops.");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1601)));
            Assert.AreEqual("Short name is incorrect. oops.", ex.Message);
        }

        [Test]
        public void UpdateComponentNoChangeTest()
        {
            var bundle = GetBundle();
            var config = ComponentMocks.GetComponentConfig(1601, 1501);
            config.LongName = "test_component_long_name_1601";
            config.ShortName = "test_component_short_name_1601";
            bundle.ComponentService.getComponentConfigById(1601).Returns(config);
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1601, 1501, 1))
            );
            Assert.AreEqual("The component config has not changed.", ex.Message);
        }

        [Test]
        public void UpdateComponentShortNameExistTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.getComponentConfigById(1610).Returns(ComponentMocks.GetComponentConfig(1610, 1510));
            bundle.ProductService.GetServerStatus(1510).Returns("ready");
            bundle.BackendHelper.validateAgainstTaxonomyNameRegEx(Arg.Any<string>()).Returns(string.Empty);
            bundle
                .ComponentService.getComponentConfigByProductIdAndName(1510, "test_component_short_name_1610")
                .Returns(ComponentMocks.GetComponentConfig(1601, 1510));
            var model = ComponentMocks.GetUpdateComponentModel(1610, 1510, 420);
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.UpdateConfig(model));
            Assert.AreEqual("The component with short name 'test_component_short_name_1610' already exists.", ex.Message);
        }

        [Test]
        public void UpdateComponentLongNameExistsTest()
        {
            var bundle = GetBundle();
            bundle.ComponentService.getComponentConfigById(1611).Returns(ComponentMocks.GetComponentConfig(1611, 1511));
            bundle.ProductService.GetServerStatus(1511).Returns("ready");
            bundle.BackendHelper.validateAgainstTaxonomyNameRegEx(Arg.Any<string>()).Returns(string.Empty);
            bundle
                .ComponentService.getComponentConfigByProductIdAndLongName(1511, "test_component_long_name_1611")
                .Returns(ComponentMocks.GetComponentConfig(1602, 1511));
            var model = ComponentMocks.GetUpdateComponentModel(1611, 1511);
            var ex = Assert.Throws<AlreadyExistsException>(() => bundle.Controller.UpdateConfig(model));
            Assert.AreEqual("The component with long name 'test_component_long_name_1611' already exists.", ex.Message);
        }

        [Test]
        public void UpdateComponentWhenNoJenkinsChangesSuccess()
        {
            var bundle = GetBundle();
            var component = ComponentMocks.GetComponentConfig();
            component.ShortName = "test_component_short_name_1601";
            bundle.ComponentService.getComponentConfigById(1601).Returns(component);
            bundle.BackendHelper.validateAgainstTaxonomyNameRegEx(Arg.Any<string>()).Returns(string.Empty);
            bundle
                .JenkinsService.FolderExists(
                    "test product short name 1501",
                    "test_product_short_name_1501/test_component_config_short_name_1601"
                )
                .Returns(true);
            bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1601, 1501, 420));
            bundle.ComponentService.Received().UpdateComponentConfig(Arg.Any<ComponentConfig>());
            bundle.ProductService.DidNotReceive().CreateJobsForComponent(Arg.Any<ComponentConfig>());
            bundle.JenkinsService.DidNotReceive().DeleteFolder(Arg.Any<string>(), Arg.Any<string>());
            bundle.JenkinsService.DidNotReceive().RenameFolder(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>());
        }

        [Test]
        public void UpdateComponentWhenJobsAreCreatedSuccess()
        {
            var bundle = GetBundle();
            var component = ComponentMocks.GetComponentConfig(1601);
            component.Active = false;
            bundle.ComponentService.getComponentConfigById(1601).Returns(component);
            bundle.Controller.UpdateConfig(ComponentMocks.GetUpdateComponentModel(1601, 1501, 420));
            bundle.ComponentService.Received().UpdateComponentConfig(Arg.Any<ComponentConfig>());
            bundle.JenkinsService.Received().FolderExists(Arg.Any<string>(), Arg.Any<string>());
            bundle.ProductService.Received().CreateJobsForComponent(Arg.Any<ComponentConfig>());
            bundle.JenkinsService.DidNotReceive().DeleteFolder(Arg.Any<string>(), Arg.Any<string>());
            bundle.JenkinsService.DidNotReceive().RenameFolder(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>());
        }

        [Test]
        public void UpdateComponentWhenFolderIsDeletedSuccess()
        {
            var bundle = GetBundle();
            var model = ComponentMocks.GetUpdateComponentModel(1601, 1501, 420);
            model.active = false;
            bundle.Controller.UpdateConfig(model);
            bundle.ComponentService.Received().UpdateComponentConfig(Arg.Any<ComponentConfig>());
            bundle.ProductService.DidNotReceive().CreateJobsForComponent(Arg.Any<ComponentConfig>());
            bundle
                .JenkinsService.Received()
                .DeleteFolder("test product short name 1501", "test_product_short_name_1501/test_component_config_short_name_1601");
            bundle.JenkinsService.DidNotReceive().RenameFolder(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>());
        }

        [Test]
        public void UpdateComponentWhenFolderIsRenamedSuccess()
        {
            var bundle = GetBundle();
            var model = ComponentMocks.GetUpdateComponentModel(1601, 1501, 420);
            model.shortName = "updated_short_name";
            bundle.Controller.UpdateConfig(model);
            bundle.ComponentService.Received().UpdateComponentConfig(Arg.Any<ComponentConfig>());
            bundle.ProductService.DidNotReceive().CreateJobsForComponent(Arg.Any<ComponentConfig>());
            bundle.JenkinsService.DidNotReceive().DeleteFolder(Arg.Any<string>(), Arg.Any<string>());
            bundle
                .JenkinsService.Received()
                .RenameFolder(
                    "test product short name 1501",
                    "test_product_short_name_1501/test_component_config_short_name_1601",
                    "updated_short_name"
                );
        }

        #endregion

        #region Unit Tests for getComponentConfigsByProductId

        [Test(Description = "Test for getComponentConfigsByProductId - Success")]
        public void getComponentConfigsByProductIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetComponentVersionsByName("TestShortName");
            JsonAssert.AreEqual(ComponentMocks.GetComponentDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetComponentConfigsByProductId

        [Test]
        public void GetComponentConfigsByProductIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetComponentConfigsByProductId(1501);
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfigDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetComponentsByConfigId

        [Test]
        public void GetComponentsByConfigIdSuccessTest()
        {
            var bundle = GetBundle();
            var mockReturnList = ComponentMocks.GetComponents();
            var expected = ComponentMocks.GetComponentDtos();
            var actual = bundle.Controller.GetComponentsByConfigId(1601);
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for ManageComponentVersion

        [Test]
        public void ManageComponentVersionNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.ManageComponentVersion(ComponentMocks.GetUpdateComponentVersionModel(1705))
            );
            Assert.AreEqual("The component with id '1705' was not found.", ex.Message);
        }

        [Test]
        public void ManageComponentVersionInvalidBuildNumber()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.ManageComponentVersion(ComponentMocks.GetUpdateComponentVersionModel(1703))
            );
            Assert.AreEqual("The next build number must be at least '200'.", ex.Message);
        }

        [Test]
        public void ManageComponentVersionSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.ManageComponentVersion(ComponentMocks.GetUpdateComponentVersionModel());
            bundle.ComponentService.Received().UpdateComponent(Arg.Is<Component>(c => c.NextBuildNumber == 100));
        }

        [Test]
        public void ManageComponentVersionNoNextBuildNumberSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.ManageComponentVersion(ComponentMocks.GetUpdateComponentVersionModel(1703, null));
            bundle.ComponentService.Received().UpdateComponent(Arg.Is<Component>(c => c.NextBuildNumber == null));
        }

        #endregion

        #endregion Tests
    }
}

using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Navigation;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ComponentServiceTest
    {
        private class TestBundle
        {
            public required IProductRepository ProductRepository { get; set; }
            public required IComponentRepository ComponentRepository { get; set; }
            public required ComponentService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            var componentRepository = Dependencies.GetInstance<IComponentRepository>();
            return new TestBundle
            {
                ProductRepository = productRepository,
                ComponentRepository = componentRepository,
                Service = new ComponentService(productRepository, componentRepository),
            };
        }

        #region Unit Tests for GetComponentID without product

        [Test]
        public void GetComponentIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentID("test component config short name 1601", "test component version 1701");
            Assert.AreEqual(1701, actual);
            bundle
                .ComponentRepository.Received()
                .getComponentByNameAndVersion("test component config short name 1601", "test component version 1701");
        }

        [Test]
        public void GetComponentIdNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentID("invalid", "invalid");
            Assert.AreEqual(-1, actual);
            bundle.ComponentRepository.Received().getComponentByNameAndVersion("invalid", "invalid");
        }

        #endregion

        #region Unit Tests for GetComponentID with product

        [Test]
        public void GetComponentIdWithProductSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentID(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701"
            );
            Assert.AreEqual(1701, actual);
            bundle.ProductRepository.Received().GetProductId("test product short name 1501");
            bundle
                .ComponentRepository.Received()
                .getComponentByProductIdAndNameAndVersion(1501, "test component config short name 1601", "test component version 1701");
        }

        [Test]
        public void GetComponentIdWithProductProductNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentID("invalid", "test component config short name 1601", "test component version 1701");
            Assert.AreEqual(-1, actual);
            bundle.ProductRepository.Received().GetProductId("invalid");
            bundle
                .ComponentRepository.DidNotReceiveWithAnyArgs()
                .getComponentByProductIdAndNameAndVersion(Arg.Any<int>(), Arg.Any<string>(), Arg.Any<string>());
        }

        [Test]
        public void GetComponentIdWithProductComponentNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentID("test product short name 1501", "invalid", "invalid");
            Assert.AreEqual(-1, actual);
            bundle.ProductRepository.Received().GetProductId("test product short name 1501");
            bundle.ComponentRepository.Received().getComponentByProductIdAndNameAndVersion(1501, "invalid", "invalid");
        }

        #endregion

        #region Unit Tests for GetComponentByProductIdAndName

        [Test]
        public void GetComponentByProductIdAndNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentByProductIdAndName(1501, "test component config short name 1601");
            Assert.AreEqual(1701, actual.ComponentId);
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
            bundle.ComponentRepository.Received().getComponentByProductIdAndName(1501, "test component config short name 1601");
        }

        #endregion

        #region Unit Tests for GetComponentByProductIdAndNameAndVersion

        [Test]
        public void GetComponentByProductIdAndNameAndVersionSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentByProductIdAndNameAndVersion(
                1501,
                "test component config short name 1601",
                "test component version 1701"
            );
            Assert.AreEqual(1701, actual.ComponentId);
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
            bundle.ComponentRepository.getComponentByProductIdAndNameAndVersion(
                1501,
                "test component config short name 1601",
                "test component version 1701"
            );
        }

        #endregion

        #region Unit Tests for CreateNewComponent

        [Test]
        public void CreateNewComponentSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateNewComponent(ComponentMocks.GetComponent());
            Assert.AreEqual(1701, actual.Component.ComponentId);
            JsonAssert.AreEqual(ComponentMocks.GetFlatComponent(), actual);
            bundle.ComponentRepository.Received().CreateNewComponent(Arg.Any<Component>());
        }

        #endregion

        #region Unit Tests for getComponentsByProductId

        [Test]
        public void GetComponentsByProductIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentsByProductId(1501);
            JsonAssert.AreEqual(ComponentMocks.GetFlatComponents(), actual);
            bundle.ComponentRepository.Received().GetComponentsByProductId(1501);
        }

        #endregion

        #region Unit Tests for getAllActiveComponents

        [Test]
        public void GetAllActiveComponentsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetAllActiveComponents();
            JsonAssert.AreEqual(ComponentMocks.GetFlatComponents(), actual);
            bundle.ComponentRepository.Received().GetAllActiveComponents();
        }

        #endregion

        #region Unit Tests for getComponentById

        [Test]
        public void GetComponentByIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentById(1701);
            Assert.AreEqual(1701, actual.ComponentId);
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
            bundle.ComponentRepository.Received().getComponentById(1701);
        }

        #endregion

        #region Unit Tests for getComponentsByName

        [Test]
        public void GetComponentsByNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentsByName("test component config short name 1601");
            JsonAssert.AreEqual(ComponentMocks.GetFlatComponents(), actual);
            bundle.ComponentRepository.Received().GetComponentsByName("test component config short name 1601");
        }

        #endregion

        #region Unit Tests for getComponentByNameAndVersion

        [Test]
        public void GetComponentByNameAndVersionSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentByNameAndVersion(
                "test component config short name 1601",
                "test component version 1701"
            );
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
        }

        #endregion

        #region Unit Tests for UpdateComponent

        [Test]
        public void UpdateComponentSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.UpdateComponent(ComponentMocks.GetComponent());
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
            bundle.ComponentRepository.Received().UpdateComponent(Arg.Any<Component>());
        }
        #endregion

        #region Unit Tests for getComponentsByConfigId

        [Test]
        public void GetComponentsByConfigIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentsByConfigId(1601);
            JsonAssert.AreEqual(ComponentMocks.GetFlatComponents(), actual);
        }
        #endregion

        #region Unit Tests for getComponentConfigsByProductId

        [Test]
        public void GetComponentConfigsByProductIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentConfigsByProductId(1501);
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfigs(), actual);
            bundle.ComponentRepository.Received().getComponentConfigsByProductId(1501);
        }
        #endregion

        #region Unit Tests for CreateNewComponentConfig
        [Test]
        public void CreateNewComponentConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateNewComponentConfig(ComponentMocks.GetComponentConfig());
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
            bundle.ComponentRepository.Received().CreateNewComponentConfig(Arg.Any<ComponentConfig>());
        }
        #endregion

        #region Unit Tests for UpdateComponentConfig

        [Test]
        public void UpdateComponentConfigSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.UpdateComponentConfig(ComponentMocks.GetComponentConfig());
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
            bundle.ComponentRepository.Received().UpdateComponentConfig(Arg.Any<ComponentConfig>());
        }
        #endregion

        #region Unit Tests for getComponentConfigById

        [Test]
        public void GetComponentConfigByIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentConfigById(1601);
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
            bundle.ComponentRepository.Received().getComponentConfigById(1601);
        }
        #endregion

        #region Unit Tests for getComponentConfigByProductIdAndName

        [Test]
        public void GetComponentConfigByProductIdAndNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentConfigByProductIdAndName(1501, "test component config short name 1601");
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
            bundle.ComponentRepository.Received().getComponentConfigByProductIdAndName(1501, "test component config short name 1601");
        }

        #endregion

        #region Unit Tests for getComponentConfigByProductIdAndLongName

        [Test]
        public void GetComponentConfigByProductIdAndLongNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.getComponentConfigByProductIdAndLongName(1501, "test component config long name 1601");
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
        }

        #endregion

        #region Unit Tests for GetComponentConfig

        [Test]
        public void GetComponentConfig()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponentConfig("test product short name 1501", "test component config short name 1601");
            JsonAssert.AreEqual(ComponentMocks.GetComponentConfig(), actual);
        }

        #endregion

        #region Unit Tests for GetComponent

        [Test]
        public void GetComponent()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetComponent(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701"
            );
            JsonAssert.AreEqual(ComponentMocks.GetComponent(), actual);
        }
        #endregion

        #region Unit Tests for GetComponentsForNavigation

        [Test]
        public void GetComponentsForNavigationTest()
        {
            var bundle = GetBundle();
            var expected = new List<ProductNodeDto>
            {
                new ProductNodeDto
                {
                    shortName = "test product short name 1501",
                    longName = "test product long name 1501",
                    isFavorite = true,
                    children = new List<ComponentNodeDto>
                    {
                        new ComponentNodeDto
                        {
                            shortName = "test component config short name 1601",
                            longName = "test component config long name 1601",
                            children = new List<VersionNodeDto>
                            {
                                new VersionNodeDto { shortName = "test component version 1701", longName = "test component version 1701" },
                                new VersionNodeDto { shortName = "test component version 1702", longName = "test component version 1702" },
                            },
                        },
                    },
                },
                new ProductNodeDto
                {
                    shortName = "test product short name 1502",
                    longName = "test product long name 1502",
                    isFavorite = false,
                    children = new List<ComponentNodeDto>
                    {
                        new ComponentNodeDto
                        {
                            shortName = "test component config short name 1602",
                            longName = "test component config long name 1602",
                            children = new List<VersionNodeDto>
                            {
                                new VersionNodeDto { shortName = "test component version 1703", longName = "test component version 1703" },
                            },
                        },
                        new ComponentNodeDto
                        {
                            shortName = "test component config short name 1603",
                            longName = "test component config long name 1603",
                            children = new List<VersionNodeDto>
                            {
                                new VersionNodeDto { shortName = "test component version 1704", longName = "test component version 1704" },
                                new VersionNodeDto { shortName = "test component version 1705", longName = "test component version 1705" },
                            },
                        },
                    },
                },
                new ProductNodeDto
                {
                    shortName = "test product short name 1503",
                    longName = "test product long name 1503",
                    isFavorite = false,
                    children = new List<ComponentNodeDto>
                    {
                        new ComponentNodeDto
                        {
                            shortName = "test component config short name 1604",
                            longName = "test component config long name 1604",
                            children = new List<VersionNodeDto>(),
                        },
                    },
                },
                new ProductNodeDto
                {
                    shortName = "test product short name 1504",
                    longName = "test product long name 1504",
                    isFavorite = false,
                    children = new List<ComponentNodeDto>(),
                },
            };
            var actual = bundle.Service.GetComponentsForNavigation();
            JsonAssert.AreEqual(expected, actual);
            bundle.ComponentRepository.Received().GetComponentsForNavigation();
        }
        #endregion
    }
}

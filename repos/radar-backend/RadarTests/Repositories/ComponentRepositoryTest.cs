using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class ComponentRepositoryTest
    {
        #region GetComponentByProductIdAndName

        [Test]
        public void GetComponentByProductIdAndNameSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByProductIdAndName(1501, "TEST component config short name 1601");
            JsonAssert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentByProductIdAndNameNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByProductIdAndName(1501, "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentByProductIdAndNameAndVersion

        [Test]
        public void GetComponentByProductIdAndNameAndVersionSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByProductIdAndNameAndVersion(
                1501,
                "TEST component config short name 1601",
                "TEST component version 1701"
            );
            JsonAssert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentByProductIdAndNameAndVersionNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByProductIdAndNameAndVersion(1501, "invalid", "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region CreateNewComponent

        [Test]
        public void CreateNewComponentSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.CreateNewComponent(
                new Component
                {
                    ComponentConfigId = 1601,
                    ComponentVersion = $"test component version 1701",
                    ProductId = 1501,
                }
            );
            Assert.AreEqual(1704, actual.Component.ComponentId);
            Assert.AreEqual("test component config long name 1601", actual.Config.LongName);
            Assert.AreEqual("test component config short name 1601", actual.Config.ShortName);
            Assert.AreEqual("test component version 1701", actual.Component.ComponentVersion);
        }

        #endregion

        #region GetComponentsByProductId

        [Test]
        public void GetComponentsByProductIdSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentsByProductId(1501);
            Assert.AreEqual(3, actual.Count());
        }

        [Test]
        public void GetComponentsByProductIdNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentsByProductId(0);
            Assert.AreEqual(0, actual.Count());
        }

        #endregion

        #region GetAllActiveComponents

        [Test]
        public void GetAllActiveComponentsSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetAllActiveComponents();
            Assert.AreEqual(3, actual.Count());
        }

        #endregion

        #region GetComponentById

        [Test]
        public void GetComponentByIdSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentById(1701);
            Assert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentByIdNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentById(0);
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentsByName

        [Test]
        public void GetComponentsByNameSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentsByName("test component config short name 1601");
            Assert.AreEqual(3, actual.Count());
            Assert.AreEqual(1701, actual.First().Component.ComponentId);
        }

        #endregion

        #region GetComponentByNameAndVersion

        [Test]
        public void GetComponentByNameAndVersionSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByNameAndVersion("test component config short name 1601", "test component version 1701");
            Assert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentByNameAndVersionNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByNameAndVersion("invalid", "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region UpdateComponent

        [Test]
        public void UpdateComponentSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var component = ComponentMocks.GetComponent();
            component.ComponentVersion = "updated version";
            component.NextBuildNumber = 999;
            component.UpdatedBy = 1401;
            var actual = repo.UpdateComponent(component);
            Assert.AreEqual("updated version", actual.ComponentVersion);
            Assert.AreEqual(999, actual.NextBuildNumber);
            Assert.AreEqual(1401, actual.UpdatedBy);
        }

        #endregion

        #region GetComponentConfigByProductAndName

        [Test]
        public void GetComponentConfigByProductAndNameSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndName(1501, "TEST component config short name 1601");
            Assert.AreEqual(1601, actual.Id);
        }

        [Test]
        public void GetComponentConfigByProductAndNameNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndName(1501, "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentByConfigIdAndVersion

        [Test]
        public void GetComponentByConfigIdAndVersionSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByConfigIdAndVersion(1601, "TEST component version 1701");
            Assert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentByConfigIdAndVersionNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentByConfigIdAndVersion(1601, "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region CreateNewComponentConfig

        [Test]
        public void CreateNewComponentConfigSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.CreateNewComponentConfig(
                new ComponentConfig
                {
                    LongName = $"test component long name",
                    ShortName = $"test component short name",
                    ProductId = 1501,
                }
            );
            Assert.AreEqual(1604, actual.Id);
            Assert.AreEqual("test component long name", actual.LongName);
            Assert.AreEqual("test component short name", actual.ShortName);
        }

        #endregion

        #region UpdateComponentConfig

        [Test]
        public void UpdateComponentConfigSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var component = ComponentMocks.GetComponentConfig();
            component.ShortName = "updated short name";
            component.LongName = "updated long name";
            component.WhitelistingPromotionState = 999;
            component.UpdatedBy = 1401;
            var actual = repo.UpdateComponentConfig(component);
            Assert.AreEqual("updated short name", actual.ShortName);
            Assert.AreEqual("updated long name", actual.LongName);
            Assert.AreEqual(999, actual.WhitelistingPromotionState);
            Assert.AreEqual(1401, actual.UpdatedBy);
        }

        #endregion

        #region UpdateComponentsByConfig

        [Test]
        public void UpdateComponentsByConfigSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var config = ComponentMocks.GetComponentConfig();
            config.UpdatedBy = 1401;
            repo.UpdateComponentsByConfig(config);
            var actual = repo.GetComponentsByConfigId(1601);
            foreach (var item in actual)
            {
                Assert.AreEqual(1401, item.Component.UpdatedBy);
            }
        }

        #endregion

        #region GetComponentConfigById

        [Test]
        public void GetComponentConfigByIdSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigById(1601);
            Assert.AreEqual(1601, actual.Id);
        }

        [Test]
        public void GetComponentConfigByIdNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigById(0);
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentConfigByProductIdAndName

        [Test]
        public void GetComponentConfigByProductIdAndNameSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndName(1501, "test component config short name 1601");
            Assert.AreEqual(1601, actual.Id);
        }

        [Test]
        public void GetComponentConfigByProductIdAndNameNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndName(1501, "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentConfigsByProductId

        [Test]
        public void GetComponentConfigsByProductIdSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigsByProductId(1501);
            Assert.AreEqual(3, actual.Count());
        }

        [Test]
        public void GetComponentConfigsByProductIdNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigsByProductId(0);
            Assert.AreEqual(0, actual.Count());
        }

        #endregion

        #region GetComponentConfigByProductIdAndLongName

        [Test]
        public void GetComponentConfigByProductIdAndLongNameSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndLongName(1501, "test component config long name 1601");
            Assert.AreEqual(1601, actual.Id);
        }

        [Test]
        public void GetComponentConfigByProductIdAndLongNameNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.getComponentConfigByProductIdAndLongName(1501, "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentConfig

        [Test]
        public void GetComponentConfigSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentConfig("test product short name 1501", "TEST component config short name 1601");
            Assert.AreEqual(1601, actual.Id);
        }

        [Test]
        public void GetComponentConfigNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentConfig("test product short name 1501", "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponent

        [Test]
        public void GetComponentSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponent(
                "test product short name 1501",
                "TEST component config short name 1601",
                "test component version 1701"
            );
            Assert.AreEqual(1701, actual.ComponentId);
        }

        [Test]
        public void GetComponentNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponent("test product short name 1501", "invalid", "invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetComponentId

        [Test]
        public void GetComponentIdSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentId(
                "test product short name 1501",
                "TEST component config short name 1601",
                "test component version 1701"
            );
            Assert.AreEqual(1701, actual);
        }

        [Test]
        public void GetComponentIdNotFound()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentId("test product short name 1501", "invalid", "invalid");
            Assert.AreEqual(-1, actual);
        }

        #endregion

        #region GetComponentsForNavigation

        [Test]
        public void GetComponentsForNavigationSuccess()
        {
            var repo = Dependencies.GetInstance<ComponentRepository>();
            var actual = repo.GetComponentsForNavigation();
            Assert.AreEqual(6, actual.Count());
            JsonAssert.AreEqual(new int[] { 1501, 1501, 1501, 1501, 1501, 1502 }, actual.Select(f => f.Product.ProductId));
            JsonAssert.AreEqual(new int?[] { 1601, 1601, 1601, 1602, 1603, null }, actual.Select(f => f.Component?.Id));
            JsonAssert.AreEqual(new int?[] { 1701, 1702, 1703, null, null, null }, actual.Select(f => f.Version?.ComponentId));
        }

        #endregion
    }
}

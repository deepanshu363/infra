using NUnit.Framework.Internal;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class QueryControllerTest
    {
        private class TestBundle
        {
            public required IProductService ProductService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required QueryController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var productService = Dependencies.GetInstance<IProductService>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            return new TestBundle
            {
                ComponentService = componentService,
                ProductService = productService,
                Controller = new QueryController(productService, componentService),
            };
        }

        #region Products
        [Test]
        public void ProductsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Products();
            JsonAssert.AreEqual(ProductMocks.GetProductDtos(), actual);
        }
        #endregion

        #region Components
        [Test]
        public void ComponentsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Components();
            JsonAssert.AreEqual(ComponentMocks.GetComponentDtos(), actual);
        }
        #endregion

        #region ProductId
        [Test]
        public void ProductIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductID("test product short name 1501");
            Assert.AreEqual(1501, actual.Result);
        }
        #endregion

        #region ComponentID
        [Test]
        public void ComponentIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentID("test component name", "test component version", "test product not used");
            Assert.AreEqual(1702, actual.Result);
        }

        [Test]
        public void ComponentIdNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentID("no component name", "no component version");
            Assert.AreEqual(-1, actual.Result);
        }
        #endregion

        #region ComponentShortName
        [Test]
        public void ComponentShortNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentShortName(1703);
            JsonAssert.AreEqual("test component config short name 1601", actual.Result);
        }

        [Test]
        public void ComponentShortNameNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentShortName(1705);
            JsonAssert.AreEqual("Not Found", actual.Result);
        }
        #endregion

        #region ComponentLongName
        [Test]
        public void ComponentLongNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentLongName(1703);
            JsonAssert.AreEqual("test component config long name 1601", actual.Result);
        }

        [Test]
        public void ComponentLongNameNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = GetBundle().Controller.ComponentLongName(1705);
            JsonAssert.AreEqual("Not Found", actual.Result);
        }
        #endregion

        #region ComponentVersionAsString
        [Test]
        public void ComponentVersionAsStringSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentVersionAsString(1703);
            JsonAssert.AreEqual("test component version 1703", actual.Result);
        }

        [Test]
        public void ComponentVersionAsStringNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentVersionAsString(1705);
            JsonAssert.AreEqual("Not Found", actual.Result);
        }
        #endregion

        #region ProductLongName
        [Test]
        public void ProductLongNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductLongName(1501);
            JsonAssert.AreEqual("test product long name 1501", actual.Result);
        }

        [Test]
        public void ProductLongNameNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductLongName(1506);
            JsonAssert.AreEqual("Not Found", actual.Result);
        }
        #endregion

        #region ProductShortName
        [Test]
        public void ProductShortNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductShortName(1501);
            JsonAssert.AreEqual("test product short name 1501", actual.Result);
        }

        [Test]
        public void ProductShortNameNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductShortName(1506);
            JsonAssert.AreEqual("Not Found", actual.Result);
        }
        #endregion

        #region ComponentVersions
        [Test]
        public void ComponentVersionsSuccessTest()
        {
            var bundle = GetBundle();
            IEnumerable<string> actual = bundle.Controller.ComponentVersions("TestShortName");
            var versions = ComponentMocks.GetComponents().Select(c => c.ComponentVersion);
            JsonAssert.AreEqual(versions, actual);
        }
        #endregion
    }
}

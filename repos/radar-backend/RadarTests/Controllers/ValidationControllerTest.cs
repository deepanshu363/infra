using RadarBackend.Controllers;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    [TestFixture]
    public class ValidationControllerTest
    {
        private class TestBundle
        {
            public required IProductService ProductService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required ValidationController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var productService = Dependencies.GetInstance<IProductService>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            return new TestBundle
            {
                ProductService = productService,
                ComponentService = componentService,
                Controller = new ValidationController(productService, componentService),
            };
        }

        #region ProductNameValidation
        [Test]
        public void ProductNameValidationSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ProductNameValidation("test product short name 1501");
            Assert.IsTrue(actual.IsValid);
        }
        #endregion

        #region ComponentNameValidation
        [Test]
        public void ComponentNameValidationSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentNameValidation("test product short name 1501", "test component config short name 1601");
            Assert.IsTrue(actual.IsValid);
        }

        [Test]
        public void ComponentNameValidationProductNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentNameValidation("invalid product name", "invalid component name");
            Assert.IsFalse(actual.IsValid);
        }

        [Test]
        public void ComponentNameValidationComponentNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentNameValidation("invalid product name", "invalid component name");
            Assert.IsFalse(actual.IsValid);
        }
        #endregion

        #region ComponentVersionValidation
        [Test]
        public void ComponentVersionValidationSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentVersionValidation(
                "test product short name 1501",
                "test component config short name 1601",
                "test component version 1701"
            );
            Assert.IsTrue(actual.IsValid);
        }

        [Test]
        public void ComponentVersionValidationProductNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentVersionValidation(
                "test product short name 1501",
                "invalid component name",
                "test component version 1701"
            );
            Assert.IsFalse(actual.IsValid);
        }

        [Test]
        public void ComponentVersionValidationComponentNotFound()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.ComponentVersionValidation(
                "invalid product name",
                "test component config short name 1601",
                "test component version 1701"
            );
            Assert.IsFalse(actual.IsValid);
        }
        #endregion
    }
}

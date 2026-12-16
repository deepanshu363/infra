using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class DockerImageControllerTest
    {
        private class TestBundle
        {
            public required IClaimHandler ClaimHandler { get; set; }
            public required IDockerImageService DockerService { get; set; }
            public required IProductService ProductService { get; set; }
            public required INotificationService NotificationService { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required DockerImageController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var dockerService = Dependencies.GetInstance<IDockerImageService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var notificationService = Dependencies.GetInstance<INotificationService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                ClaimHandler = claimHandler,
                DockerService = dockerService,
                ProductService = productService,
                NotificationService = notificationService,
                TimeProvider = timeProvider,
                Controller = new DockerImageController(claimHandler, dockerService, productService, notificationService, timeProvider),
            };
        }

        #region Unit Tests for Images [GET]

        [Test]
        public void ImagesWithoutProductSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Images(null);
            Assert.AreEqual(DockerMocks.GetImageDtos(), actual);
        }

        [Test]
        public void ImagesWithProductSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Images("test product short name 1501");
            Assert.AreEqual(DockerMocks.GetImageDtos(), actual);
        }

        [Test]
        public void ImagesWithProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Images("test"));
            Assert.AreEqual("The product with name 'test' was not found.", ex.Message);
        }
        #endregion

        #region Unit Tests for Nodes [GET]

        [Test]
        public void NodesSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Nodes();
            JsonAssert.AreEqual(DockerMocks.GetNodeDtos(), actual);
        }

        #endregion

        #region Unit Tests for Create [POST]

        [Test]
        public void CreateValidWithoutProductSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Create(DockerMocks.GetRequest());
            JsonAssert.AreEqual(DockerMocks.GetImageDto(), actual);
        }

        [Test]
        public void CreateValidWithProductSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Create(DockerMocks.GetRequest(2901, "test product short name 1501"));
            Assert.AreEqual(DockerMocks.GetImageDto(2901, "test_labels_1", 1501), actual);
        }
        #endregion

        #region Unit Tests for Update [POST]

        [Test]
        public void UpdateValidSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Update(DockerMocks.GetRequest());
            Assert.AreEqual(DockerMocks.GetImageDto(), actual);
        }

        [Test]
        public void UpdateImageNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Update(DockerMocks.GetRequest(0)));
            Assert.AreEqual("The docker image with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for Delete [POST]

        [Test]
        public void DeleteValidSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Controller.Delete(new DeleteByIdModel { Id = 2901 });
            bundle.DockerService.Received().DeleteImage(2901);
        }

        [Test]
        public void DeleteImageNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Delete(new DeleteByIdModel { Id = 0 }));
            Assert.AreEqual("The docker image with id '0' was not found.", ex.Message);
        }

        #endregion
    }
}

using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class DockerImageServiceTest
    {
        private class TestBundle
        {
            public required IDockerImageRepository Repository { get; set; }
            public required DockerImageService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repository = Dependencies.GetInstance<IDockerImageRepository>();
            return new TestBundle { Repository = repository, Service = new DockerImageService(repository) };
        }

        #region Unit Tests for GetNodes

        [Test]
        public void GetNodesSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetNodes();
            JsonAssert.AreEqual(DockerMocks.GetNodeDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetImages

        [Test]
        public void GetImagesSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetImages(d => true);
            JsonAssert.AreEqual(DockerMocks.GetImageDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetNodeByKey

        [Test]
        public void GetNodeByKeySuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetNodeByKey("centos")!;
            JsonAssert.AreEqual(DockerMocks.GetNode(), actual);
        }

        #endregion

        #region Unit Tests for CreateImage

        [Test]
        public void CreateImageSuccessTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetImage();
            var actual = bundle.Service.CreateImage(image);
            JsonAssert.AreEqual(DockerMocks.GetImageDto(2901, "test_label_1 test_label_2"), actual);
        }

        #endregion

        #region Unit Tests for GetImageSuccess

        [Test]
        public void GetImageSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetImage(2901)!;
            JsonAssert.AreEqual(DockerMocks.GetImage(), actual);
        }

        #endregion

        #region Unit Tests for GetLabels

        [Test]
        public void GetLabelsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetLabels(2901);
            JsonAssert.AreEqual("test_label_1 test_label_2", actual);
        }

        #endregion

        #region Unit Tests for UpdateImage

        [Test]
        public void UpdateImageSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.UpdateImage(DockerMocks.GetImage());
            JsonAssert.AreEqual(DockerMocks.GetImageDto(2901, "test_label_1 test_label_2"), actual);
        }

        #endregion

        #region Unit Tests for DeleteImage

        [Test]
        public void DeleteImageSuccessTest()
        {
            var bundle = GetBundle();
            bundle.Service.DeleteImage(2901);
            bundle.Repository.Received().DeleteImage(2901);
        }

        #endregion

        #region Unit Tests for ValidateModel

        [Test]
        public void ValidateModelWithoutProductSuccessTest()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() => bundle.Service.ValidateModel(DockerMocks.GetRequest(), DockerMocks.GetNode(), -1));
        }

        [Test]
        public void ValidateModelWithProductSuccessTest()
        {
            var bundle = GetBundle();
            var request = DockerMocks.GetRequest();
            request.ProductName = "test";
            Assert.DoesNotThrow(() => bundle.Service.ValidateModel(request, DockerMocks.GetNode(), 123));
        }

        [Test]
        public void ValidateModelNodeNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.ValidateModel(DockerMocks.GetRequest(), null, 123));
            Assert.AreEqual("The docker node with key 'test node key' was not found.", ex.Message);
        }

        [Test]
        public void ValidateModelProductNotFoundTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.ProductName = "test";
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.ValidateModel(image, DockerMocks.GetNode(), -1));
            Assert.AreEqual("The product with name 'test' was not found.", ex.Message);
        }

        [Test]
        public void ValidateModelNamingViolationTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Labels = "^^ label with illegal charaters &&";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.ValidateModel(image, DockerMocks.GetNode(), 123));
            Assert.AreEqual("Labels contains illegal characters.", ex.Message);
        }

        #endregion

        #region Unit Tests for ValidateDockerImagesValues

        [Test]
        public void ValidateValuesSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ValidateValues(DockerMocks.GetRequest());
            Assert.IsEmpty(actual);
        }

        [Test]
        public void ValidateValuesLabelsViolationSuccessTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Labels = "^^ label with illegal charaters &&";
            var actual = bundle.Service.ValidateValues(image);
            StringAssert.Contains("Labels contains illegal characters", actual);
        }

        [Test]
        public void ValidateValuesMaxLengthSuccessTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Labels = DockerMocks.GetLongString();
            var actual = bundle.Service.ValidateValues(image);
            StringAssert.Contains("Labels has more than 200 characters.", actual);
        }

        [Test]
        public void ValidateValuesImageViolationSuccessTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Image = "^^ image with illegal charaters &&";
            var actual = bundle.Service.ValidateValues(image);
            StringAssert.Contains("Image contains illegal characters", actual);
        }

        [Test]
        public void ValidateValuesImageMaxLengthSuccessTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Image = DockerMocks.GetLongString();
            var actual = bundle.Service.ValidateValues(image);
            StringAssert.Contains("Image has more than 200 characters.", actual);
        }

        #endregion

        #region Unit Tests for ValidateDockerImagesValues

        [Test]
        public void ParseLabelsTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Labels = "  test_label_1   test_label_2  ";
            var actual = bundle.Service.ParseLabels(image, image.Id);
            var expected = new List<DockerLabel>
            {
                new DockerLabel { DockerImageId = 2901, Label = "test_label_1" },
                new DockerLabel { DockerImageId = 2901, Label = "test_label_2" },
            };
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for NormalizeDockerImagePath

        [Test]
        public void NormalizeDockerImagePathTest()
        {
            var bundle = GetBundle();
            var image = DockerMocks.GetRequest();
            image.Image = "  Image with leading and trailing spaces  ";
            var actual = bundle.Service.NormalizeDockerImagePath(image.Image);
            StringAssert.Contains("Image with leading and trailing spaces", actual);
        }
        #endregion
    }
}

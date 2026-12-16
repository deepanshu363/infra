using System.Linq.Expressions;
using System.Text.RegularExpressions;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Docker;
using RadarBackend.Models.Output.Docker;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class DockerImageService(IDockerImageRepository dockerImageRepository) : IDockerImageService
    {
        /// <summary>
        /// Get a list of FlatDockerImage with given predicate
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of DockerImages</param>
        /// <returns>A list of DockerImagesDto</returns>
        public IEnumerable<DockerImageDto> GetImages(Expression<Func<FlatDockerImage, bool>> predicate) =>
            GroupImages(dockerImageRepository.GetImages(predicate));

        /// <summary>
        /// Create a list of all docker nodes
        /// </summary>
        /// <returns>A list of DockerNodeDto</returns>
        public IEnumerable<DockerNodeDto> GetNodes()
        {
            return dockerImageRepository.GetNodes().Select(d => DockerNodeDto.Create(d));
        }

        /// <summary>
        /// Get a docker node by a given node key
        /// </summary>
        /// <param name="nodeKey">DockerNode key</param>
        /// <returns>A DockerNode with the given key</returns>
        public DockerNode? GetNodeByKey(string nodeKey)
        {
            return dockerImageRepository.GetNodeByKey(nodeKey);
        }

        /// <summary>
        /// Create a new docker image
        /// </summary>
        /// <param name="dockerImage">The new docker image</param>
        /// <returns>The created docker image</returns>
        public DockerImageDto CreateImage(DockerImage dockerImage) => GroupImages(dockerImageRepository.CreateImage(dockerImage)).Single();

        /// <summary>
        /// Update a docker image
        /// </summary>
        /// <param name="dockerImage">The updated docker image</param>
        /// <returns>The updated docker image</returns>
        public DockerImageDto UpdateImage(DockerImage dockerImage) => GroupImages(dockerImageRepository.UpdateImage(dockerImage)).Single();

        /// <summary>
        /// Get a Docker Image
        /// </summary>
        /// <param name="id">The Id of the DockerImage to fetch</param>
        /// <returns>A docker image</returns>
        public DockerImage? GetImage(int id)
        {
            return dockerImageRepository.GetImage(id);
        }

        /// <summary>
        /// Get a list of labels for a docker image
        /// </summary>
        /// <param name="id">Docker image id</param>
        /// <returns>A list of labels</returns>
        public string GetLabels(int id)
        {
            return dockerImageRepository.GetLabels(id);
        }

        /// <summary>
        /// Delete a given DockerImage by its id
        /// </summary>
        /// <param name="id">The id of the image to delete</param>
        public void DeleteImage(int id)
        {
            dockerImageRepository.DeleteImage(id);
        }

        /// <summary>
        /// Groups a list of flat docker images with labels into docker image dto objects
        /// </summary>
        /// <param name="images">The collection to group</param>
        /// <returns>The grouped docker images</returns>
        private static IEnumerable<DockerImageDto> GroupImages(IEnumerable<FlatDockerImage> images) =>
            images.GroupBy(
                image => DockerImageDto.Create(image.DockerImage, image.DockerNode, image.Product),
                (image, group) =>
                {
                    image.Labels = string.Join(
                        " ",
                        group.Where(l => l.DockerLabel != null).OrderBy(l => l.DockerLabel).Select(l => l.DockerLabel)
                    );
                    return image;
                }
            );

        /// <summary>
        /// A request is valid if:
        ///   - A dockerNode exist with the given node key
        ///   - Values aren't null or empty (except ProductName)
        ///   - A product exist with given ProductName (if not null)
        ///   - Validate that maximum field lengths are enforced and that non-essential special characters are disallowed
        /// </summary>
        public void ValidateModel(CreateDockerImageModel image, DockerNode dockerNode, int productId)
        {
            // Verifying dockerNode with given node key
            if (dockerNode == null)
            {
                throw new NotFoundException("docker node", image.NodeKey, "key");
            }
            // Verify Product with given product short name
            if (!string.IsNullOrEmpty(image.ProductName) && productId == -1)
            {
                throw new NotFoundException("product", image.ProductName);
            }
            // Validate that maximum field lengths are enforced and that non-essential special characters are disallowed
            var namingValidationError = ValidateValues(image);
            if (!string.IsNullOrEmpty(namingValidationError))
            {
                throw new BadRequestException(namingValidationError);
            }
        }

        /// <summary>
        /// Validates docker image 'Image' and 'Labels'
        /// </summary>
        /// <param name="image">The DockerImageRequest to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string ValidateValues(CreateDockerImageModel image)
        {
            // allow a-z A-Z 0-9 spaces slashes underscores dashes dot and colon
            var regex = new Regex(@"^[\w ._\-/:\\]+$");
            if (!regex.IsMatch(image.Labels))
            {
                return "Labels contains illegal characters.";
            }
            if (image.Labels.Length > 200)
            {
                return "Labels has more than 200 characters.";
            }
            if (!regex.IsMatch(image.Image))
            {
                return "Image contains illegal characters.";
            }
            if (image.Image.Length > 200)
            {
                return "Image has more than 200 characters.";
            }
            return string.Empty;
        }

        /// <summary>
        /// Parse a label string into a collection that can be used to perform database operations
        /// </summary>
        /// <param name="image">The docker image model</param>
        /// <param name="id">The docker image id</param>
        /// <returns>The parsed collection of labels from the model</returns>
        public ICollection<DockerLabel> ParseLabels(CreateDockerImageModel image, int id)
        {
            var labels = new List<DockerLabel>();
            labels.AddRange(
                image
                    .Labels.Trim()
                    .Split(' ')
                    .ToList()
                    .Where(label => label.Length > 0)
                    .Distinct()
                    .Select(label => new DockerLabel { DockerImageId = id, Label = label })
            );
            return labels;
        }

        /// <summary>
        /// Remove any leading or trailing spaces in docker image path
        /// </summary>
        /// <param name="image">Docker image</param>
        /// <returns>Docker image without leading or trailing spaces</returns>
        public string NormalizeDockerImagePath(string image)
        {
            return image.Trim();
        }
    }
}

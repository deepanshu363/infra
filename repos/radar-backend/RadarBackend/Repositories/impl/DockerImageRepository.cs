using System.Linq.Expressions;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Docker;

namespace RadarBackend.Repositories.impl
{
    public class DockerImageRepository(BaseContext context) : IDockerImageRepository
    {
        /// <summary>
        /// Get a list of FlatDockerImage with given predicate
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of DockerImages</param>
        /// <returns>A list of FlatDockerImage</returns>
        public IEnumerable<FlatDockerImage> GetImages(Expression<Func<FlatDockerImage, bool>> predicate)
        {
            return (
                from DockerImage in context.DockerImages.AsNoTracking()

                join DockerNode in context.DockerNodes.AsNoTracking() on DockerImage.Node equals DockerNode.Id into join1
                from DockerNode in join1.DefaultIfEmpty()

                join Product in context.Products.AsNoTracking() on DockerImage.ProductId equals Product.ProductId into join2
                from Product in join2.DefaultIfEmpty()

                join DockerLabel in context.DockerLabels.AsNoTracking() on DockerImage.Id equals DockerLabel.DockerImageId into join3
                from DockerLabel in join3.DefaultIfEmpty()

                select new FlatDockerImage
                {
                    DockerImage = DockerImage,
                    DockerNode = DockerNode,
                    DockerLabel = DockerLabel.Label,
                    Product = Product,
                }
            )
                .Where(predicate)
                .ToList();
        }

        /// <summary>
        /// Create a list of all DockerNode
        /// </summary>
        /// <returns>A List of DockerNode</returns>
        public IEnumerable<DockerNode> GetNodes()
        {
            return context.DockerNodes.AsNoTracking().ToList();
        }

        /// <summary>
        /// Create a new DockerImage
        /// </summary>
        /// <param name="dockerImage">The new dockerImage</param>
        /// <returns>A docker image with the new id</returns>
        public IEnumerable<FlatDockerImage> CreateImage(DockerImage dockerImage)
        {
            context.DockerImages.Add(dockerImage);
            context.SaveChanges();
            var node = context.DockerNodes.Single(i => i.Id == dockerImage.Node);
            return dockerImage
                .DockerLabels.Select(label => new FlatDockerImage
                {
                    DockerImage = dockerImage,
                    DockerNode = node,
                    DockerLabel = label.Label,
                    Product = dockerImage.Product,
                })
                .ToList();
        }

        /// <summary>
        /// Get a docker node by a given node key
        /// </summary>
        /// <param name="nodeKey">DockerNode key</param>
        /// <returns>A DockerNode with the given key</returns>
        public DockerNode? GetNodeByKey(string nodeKey)
        {
            return context.DockerNodes.AsNoTracking().SingleOrDefault(d => d.Key == nodeKey);
        }

        /// <summary>
        /// Get the product ID for a docker image
        /// </summary>
        /// <param name="id">Docker Image Id</param>
        /// <returns>A product id or -1 if not found</returns>
        public int GetProductIdForImage(int id)
        {
            var image = context.DockerImages.AsNoTracking().SingleOrDefault(d => d.Id == id);
            if (image == null || image.ProductId == null)
            {
                return -1;
            }
            return image.ProductId.Value;
        }

        /// <summary>
        /// Get a docker image
        /// </summary>
        /// <param name="id">Docker Image Id</param>
        /// <returns>A docker image</returns>
        public DockerImage? GetImage(int id)
        {
            return context.DockerImages.AsNoTracking().SingleOrDefault(d => d.Id == id);
        }

        /// <summary>
        /// Get a list of labels for a docker image
        /// </summary>
        /// <param name="id">Docker Image Id</param>
        /// <returns>A list of labels</returns>
        public string GetLabels(int id)
        {
            return string.Join(" ", context.DockerLabels.AsNoTracking().Where(l => l.DockerImageId == id).Select(l => l.Label));
        }

        /// <summary>
        /// Update an existing Docker Image
        /// </summary>
        /// <param name="dockerImage">The values that will be used to update the Docker Image</param>
        /// <returns>The updated docker imaged</returns>
        public IEnumerable<FlatDockerImage> UpdateImage(DockerImage dockerImage)
        {
            var updatedDockerImage = context.DockerImages.Include(i => i.DockerLabels).Single(d => d.Id == dockerImage.Id);
            context.DockerLabels.RemoveRange(updatedDockerImage.DockerLabels);
            updatedDockerImage.UpdatedBy = dockerImage.UpdatedBy;
            updatedDockerImage.UpdatedOn = dockerImage.UpdatedOn;
            updatedDockerImage.Node = dockerImage.Node;
            updatedDockerImage.Image = dockerImage.Image;
            updatedDockerImage.Is64Bit = dockerImage.Is64Bit;
            updatedDockerImage.DockerLabels = dockerImage.DockerLabels;
            context.SaveChanges();
            var node = context.DockerNodes.AsNoTracking().Single(i => i.Id == dockerImage.Node);
            var product = context.Products.AsNoTracking().SingleOrDefault(i => i.ProductId == dockerImage.ProductId);
            return updatedDockerImage
                .DockerLabels.Select(label => new FlatDockerImage
                {
                    DockerImage = updatedDockerImage,
                    DockerNode = node,
                    DockerLabel = label.Label,
                    Product = product,
                })
                .ToList();
        }

        /// <summary>
        /// Delete a given DockerImage by its id
        /// </summary>
        /// <param name="id">The id of the image to delete</param>
        public void DeleteImage(int id)
        {
            var dockerImage = context.DockerImages.Include(i => i.DockerLabels).Single(d => d.Id == id);
            context.DockerLabels.RemoveRange(dockerImage.DockerLabels);
            context.DockerImages.Remove(dockerImage);
            context.SaveChanges();
        }
    }
}

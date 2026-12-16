using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;

namespace RadarBackend.Repositories.impl
{
    public class ArtifactsRepository(BaseContext context, TimeProvider timeProvider) : IArtifactsRepository
    {
        /// <summary>
        /// Get list of artifacts by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The list of artifacts</returns>
        public IEnumerable<FlatScannedArtifact> Get(int buildRecordId)
        {
            return (
                from BuildRecord in context.BuildRecords.AsNoTracking()
                join BuildArtifactArtifactory in context.BuildArtifactArtifactories.AsNoTracking()
                    on BuildRecord.BuildRecordId equals BuildArtifactArtifactory.BuildRecordId
                join ArtifactoryInstance in context.ArtifactoryInstances.AsNoTracking()
                    on BuildArtifactArtifactory.ArtifactoryInstanceId equals ArtifactoryInstance.Id
                join ScannedArtifact in context.ScannedArtifacts.AsNoTracking()
                    on BuildRecord.BuildRecordId equals ScannedArtifact.BuildRecordId
                where BuildRecord.BuildRecordId == buildRecordId
                select new FlatScannedArtifact
                {
                    Artifact = ScannedArtifact,
                    Instance = ArtifactoryInstance,
                    Url = BuildArtifactArtifactory.ArtifactoryUrl,
                    Root = BuildArtifactArtifactory.ArtifactsRoot,
                }
            ).ToList();
        }

        /// <summary>
        /// Set the artifacts for a build record id
        /// </summary>
        /// <param name="model"></param>
        public void Set(ArtifactsModel model)
        {
            foreach (var file in model.Files)
            {
                var existingFile = context.ScannedArtifacts.SingleOrDefault(a =>
                    a.BuildRecordId == model.BuildRecordId && a.Path == file.Path
                );
                if (existingFile != null)
                {
                    existingFile.Checksum = file.Checksum;
                    existingFile.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
                }
                else
                {
                    var artifact = new ScannedArtifact
                    {
                        BuildRecordId = model.BuildRecordId,
                        Checksum = file.Checksum,
                        Path = file.Path,
                        CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                        UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    };
                    context.ScannedArtifacts.Add(artifact);
                }
            }
            context.SaveChanges();
        }
    }
}

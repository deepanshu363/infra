using Amazon.Batch;
using Amazon.Batch.Model;

namespace RadarBackend.Aws.impl
{
    public class AwsBatchJob(IAwsConfiguration configuration, IAmazonBatch client) : IAwsBatchJob
    {
        /// <summary>
        /// Triggers avscan on AWS
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="productId">The product id</param>
        /// <param name="productShortName">The product short name</param>
        /// <param name="componentShortName">The component short name</param>
        /// <param name="orbitPypelineVersion">The Orbit pypeline version</param>
        /// <returns>The id of the triggered batch job</returns>
        public async Task<string> AvScan(
            int buildRecordId,
            int productId,
            string productShortName,
            string componentShortName,
            string orbitPypelineVersion
        )
        {
            var environment = configuration.RadarEnvironment;
            productShortName = productShortName.Replace(" ", "_");
            componentShortName = componentShortName.Replace(" ", "_");
            var request = new SubmitJobRequest
            {
                JobDefinition = configuration.AvScanJobDefinition,
                JobQueue = configuration.AvScanJobQueue,
                JobName = $"orbit-avscan-{environment}-{productShortName}-{componentShortName}-{buildRecordId}",
                // parameter overrides for the job are passed in
                // simple dictionary
                Parameters = new Dictionary<string, string>
                {
                    { "Env", environment },
                    { "buildRecordId", buildRecordId.ToString() },
                    { "productId", productId.ToString() },
                },
                Tags = new Dictionary<string, string>
                {
                    { "Name", "orbit-av-scan" },
                    { "Environment", environment },
                    { "Product", productShortName },
                },
                ContainerOverrides = new ContainerOverrides
                {
                    Environment = new List<Amazon.Batch.Model.KeyValuePair>
                    {
                        new Amazon.Batch.Model.KeyValuePair { Name = "ORBIT_PYPELINE_VERSION", Value = orbitPypelineVersion },
                    },
                },
            };
            var response = await client.SubmitJobAsync(request);
            return response.JobId;
        }
    }
}

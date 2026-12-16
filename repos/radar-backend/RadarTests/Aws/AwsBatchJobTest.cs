using Amazon.Batch;
using Amazon.Batch.Model;
using NSubstitute;
using RadarBackend.Aws;
using RadarBackend.Aws.impl;

namespace RadarTests.Aws
{
    public class AWSBatchJobTest
    {
        [Test]
        public async Task AvScanTest()
        {
            var configuration = Substitute.For<IAwsConfiguration>();
            var client = Substitute.For<IAmazonBatch>();
            client.SubmitJobAsync(Arg.Any<SubmitJobRequest>()).Returns(new SubmitJobResponse { JobId = "jobId123" });
            var awsBatchJob = new AwsBatchJob(configuration, client);
            string actual = await awsBatchJob.AvScan(
                3401,
                1501,
                "test product short name 1501",
                "test component config short name 1601",
                "1.0.0"
            );
            Assert.AreEqual("jobId123", actual);
        }
    }
}

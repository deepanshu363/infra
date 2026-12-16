namespace RadarBackend.Aws
{
    public interface IAwsBatchJob
    {
        Task<string> AvScan(
            int buildRecordId,
            int productId,
            string productShortName,
            string componentShortName,
            string orbitPypelineVersion
        );
    }
}

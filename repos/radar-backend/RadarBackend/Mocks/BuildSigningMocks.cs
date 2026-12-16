using RadarBackend.Models.Local.Build;

namespace RadarBackend.Mocks
{
    public class BuildSigningMocks
    {
        public static BuildSigningModel GetBuildSigningModel(int buildrecord_id = 3401, int buildnode_id = 8201) =>
            new BuildSigningModel
            {
                BuildRecordID = buildrecord_id,
                CertificateIdentity = "TestCert",
                Tool = "TestTool",
                Status = "TestStatus",
                TimestampServer = "TestTimestampServer",
                FileName = "TestFile",
                BuildNode = buildnode_id,
            };
    }
}

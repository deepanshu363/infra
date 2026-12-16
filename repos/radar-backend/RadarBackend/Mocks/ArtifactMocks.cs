using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Artifactory;

namespace RadarBackend.Mocks
{
    public class ArtifactMocks
    {
        public static ArtifactoryInstanceDto GetArtifactoryInstanceDto(int id = 1001, bool active = true) =>
            new ArtifactoryInstanceDto
            {
                Active = active,
                BuildUrlFormat = $"test format {id}",
                CredentialId = $"test credential {id}",
                Domain = $"test domain {id}",
                Id = id,
                Name = $"test instance {id}",
                Url = $"test url {id}",
            };

        public static IEnumerable<ArtifactoryInstanceDto> GetArtifactoryInstancesDto() =>
            [GetArtifactoryInstanceDto(1001, true), GetArtifactoryInstanceDto(1002, true), GetArtifactoryInstanceDto(1003, false)];

        public static ArtifactoryInstance GetArtifactoryInstance(int id = 1001, bool active = true) =>
            new ArtifactoryInstance
            {
                Active = active,
                BuildUrlFormat = $"test format {id}",
                CredentialId = $"test credential {id}",
                Domain = $"test domain {id}",
                Id = id,
                Name = $"test instance {id}",
                Url = $"test url {id}",
            };

        public static IEnumerable<ArtifactoryInstance> GetArtifactoryInstances() =>
            [GetArtifactoryInstance(1001, true), GetArtifactoryInstance(1002, true), GetArtifactoryInstance(1003, false)];

        public static BuildArtifactArtifactoryModel GetArtifactModel(string server = "test url 1001") =>
            new BuildArtifactArtifactoryModel
            {
                ArtifactoryBuildURL = "test artifact build url",
                ArtifactoryServer = server,
                ArtifactoryURL = "test artifact url",
                ArtifactsRoot = "test artifact root",
            };

        public static BuildArtifactArtifactoryModel GetEmptyArtifactModel() =>
            new BuildArtifactArtifactoryModel
            {
                ArtifactoryBuildURL = string.Empty,
                ArtifactoryServer = string.Empty,
                ArtifactoryURL = string.Empty,
                ArtifactsRoot = string.Empty,
            };

        public static BuildArtifactFileshareModel GetFileshareModel() =>
            new BuildArtifactFileshareModel { Server = "test file server", RelativePath = "test file path" };

        public static BuildArtifactFileshareModel GetEmptyFileshareModel() =>
            new BuildArtifactFileshareModel { Server = string.Empty, RelativePath = string.Empty };

        public static ArtifactoryUrlModel GetArtifactoryUrlModel(string name = "test instance 1001") =>
            new ArtifactoryUrlModel
            {
                ArtifactoryBuildURL = "test artifact build url",
                ArtifactoryURL = "test artifact url",
                ArtifactoryInstanceName = name,
                ArtifactsRoot = "test artifact root",
                BuildRecordID = 3401,
            };

        public static BuildArtifactArtifactory GetBuildArtifactArtifactory(
            int build_record_id = 3401,
            int user_id = 1401,
            int instance_id = 1001
        ) =>
            new BuildArtifactArtifactory
            {
                BuildRecordId = build_record_id,
                ArtifactoryUrl = "https://artifactory.trellix.com/",
                ArtifactoryBuildUrl = $"https://artifactory.trellix.com/{instance_id}/",
                ArtifactsRoot = "root/",
                CreatedOn = DateTime.UtcNow,
                CreatedBy = user_id,
                ArtifactoryInstanceId = instance_id,
            };

        public static IEnumerable<BuildArtifactArtifactory> GetBuildArtifactArtifactories(int build_record_id = 3401) =>
            [
                GetBuildArtifactArtifactory(build_record_id++),
                GetBuildArtifactArtifactory(build_record_id++),
                GetBuildArtifactArtifactory(build_record_id++),
            ];

        public static ScannedArtifact GetScannedArtifact(int id = 4701, int build_record_id = 3401) =>
            new ScannedArtifact
            {
                Id = id,
                BuildRecordId = build_record_id,
                Path = $"/artifact/path/{id}",
                Checksum = $"checksum_{id}",
                CreatedOn = DateTime.UtcNow,
                UpdatedOn = DateTime.UtcNow,
            };

        public static IEnumerable<ScannedArtifact> GetScannedArtifacts(int id = 4701, int build_record_id = 3401) =>
            [GetScannedArtifact(id++), GetScannedArtifact(id++), GetScannedArtifact(id++, build_record_id)];

        public static FlatScannedArtifact GetFlatScannedArtifact(int id = 4701, int instance_id = 1001) =>
            new FlatScannedArtifact
            {
                Artifact = GetScannedArtifact(id),
                Instance = GetArtifactoryInstance(instance_id),
                Url = $"http://example.url/{id}",
                Root = $"/root/{id}",
            };

        public static IEnumerable<FlatScannedArtifact> GetFlatScannedArtifacts(int id = 4701, int build_record_id = 3401) =>
            [GetFlatScannedArtifact(id++), GetFlatScannedArtifact(id++), GetFlatScannedArtifact(id++, build_record_id)];

        public static ArtifactsFile GetArtifactsFile(int id = 4701) =>
            new ArtifactsFile { Path = $"/artifact/path/{id}", Checksum = $"checksum_{id}" };

        public static IEnumerable<ArtifactsFile> GetArtifactsFiles(int id = 4701) =>
            [GetArtifactsFile(id++), GetArtifactsFile(id++), GetArtifactsFile(id++)];

        public static ArtifactsModel GetArtifactsModel(int id = 4701, int build_record_id = 3401) =>
            new ArtifactsModel { BuildRecordId = build_record_id, Files = GetArtifactsFiles(id) };

        public static ScannedArtifactDto GetScannedArtifactDto(int id = 4701) =>
            new ScannedArtifactDto
            {
                Id = id,
                Checksum = $"checksum_{id}",
                Path = $"/artifact/path/{id}",
            };

        public static IEnumerable<ScannedArtifactDto> GetScannedArtifactDtos(int id = 4701) =>
            [GetScannedArtifactDto(id++), GetScannedArtifactDto(id++), GetScannedArtifactDto(id++)];

        public static ScannedArtifactsDto GetScannedArtifactsDto(int id = 4701, int instance_id = 1001) =>
            new ScannedArtifactsDto
            {
                ArtifactoryInstanceId = instance_id,
                ArtifactoryInstanceName = GetArtifactoryInstance(instance_id).Name,
                ArtifactoryInstanceUrl = GetArtifactoryInstance(instance_id).Url,
                ArtifactoryCredentialId = GetArtifactoryInstance(instance_id).CredentialId,
                Url = $"http://example.url/{id}",
                Root = $"/root/{id}",
                Artifacts = GetScannedArtifactDtos(id),
            };
    }
}

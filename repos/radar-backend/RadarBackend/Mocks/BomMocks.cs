using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Models.Output.Bom.External;

namespace RadarBackend.Mocks
{
    public class BomMocks
    {
        public static IEnumerable<int> GetEcmMockMasterRecordIds() => [8001, 8002, 8003];

        public static Bom GetBom(int id = 5101) =>
            new Bom
            {
                BomId = id,
                BomType = "test bom type 5101",
                BuildSystem = $"test build system {id}",
                BuildSystemVersion = $"test build system version {id}",
                BomLocked = 0,
                BuildRecordId = id - 1700,
                EcmMockMasterRecordId = 8001,
                AntiVirusDatVer = $"test av version {id}",
            };

        public static BomModel GetBomModel(int id = 5101) =>
            new BomModel
            {
                BuildRecordId = id - 1700,
                BomType = "test bom type 5101",
                BuildSystem = $"test build system {id}",
                BuildSystemVersion = $"test build system version {id}",
            };

        public static SymbolTransactionModel GetSymbolTransactionModel(int id = 3401) =>
            new SymbolTransactionModel { BuildRecordId = id, TransactionId = "0000000926" };

        public static EcmMockMasterRecord GetEcmMockMasterRecord(int id = 3401) =>
            new EcmMockMasterRecord { BuildRecordID = id, EcmMockMasterRecordId = 8001 };

        public static CodeExportModel GetCodeExportModel(int id = 3401) =>
            new CodeExportModel
            {
                BomType = "build",
                BuildRecordId = id,
                Credential = "test credential",
                ScmCommit = "test commit",
                ScmType = "test scm type",
                ScmVersion = "test version",
                ScmUrl = "https://github.trellix.com/a/b.git",
            };

        public static ArtifactoryDependencyModel GetArtifactoryDependencyModel(int id = 3401, string name = "test instance 1001") =>
            new ArtifactoryDependencyModel
            {
                BuildRecordId = id,
                Files = new List<string>(),
                Root = "test root",
                ArtifactoryInstanceName = name,
            };

        public static EcmDependencyModel GetEcmDependencyModel(int id = 3401) =>
            new EcmDependencyModel
            {
                BomType = "build",
                BuildRecordId = id,
                EcmBuildNumber = 10,
                EcmMasterId = "test master id",
                EcmPackageNumber = 20,
                EcmProjectName = "test project",
                EcmVersion = "test version",
            };

        public static OrbitDependencyModel GetOrbitDependencyModel(int id = 3401) =>
            new OrbitDependencyModel
            {
                BomType = "test bom type",
                BuildRecordId = id,
                DependencyBuildRecordId = 3403,
            };

        public static IEnumerable<FlatOrbitDependency> GetFlatOrbitDependencies() =>
            [
                new FlatOrbitDependency
                {
                    OrbitDependency = new OrbitDependency
                    {
                        BomId = 5101,
                        BomType = "test bom type",
                        OrbitDependencyId = 3402,
                        DependencyBuildRecordId = 3403,
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    },
                    Product = ProductMocks.GetProduct(),
                    Config = ComponentMocks.GetComponentConfig(),
                    Component = ComponentMocks.GetComponent(),
                    BuildRecord = BuildRecordMocks.GetBuildRecord(),
                    BuildMilestone = BuildMilestoneMocks.GetMilestone(),
                    Bom = GetBom(),
                },
            ];

        public static IEnumerable<GitCheckoutDto> GetGitCheckoutsDtoResultList() =>
            new List<GitCheckoutDto>
            {
                new GitCheckoutDto
                {
                    CodeExportId = 8401,
                    Path = "test_path_3501",
                    GithubInstanceName = "test instance 1101",
                    Hash = "test_commit_3501",
                    Url = "https://1101.example.com/test_path_3501/commit/test_commit_3501",
                    QwietAIScans = [],
                },
                new GitCheckoutDto
                {
                    CodeExportId = 8402,
                    Path = "test_path_3501",
                    GithubInstanceName = "test instance 1101",
                    Hash = "test_commit_3501",
                    Url = "https://1101.example.com/test_path_3501/commit/test_commit_3501",
                    QwietAIScans = [],
                },
            };

        public static BomDto GetBomDto() =>
            new BomDto
            {
                BuildRecordID = 3401,
                BomType = "test bom type 5101",
                BuildSystem = "test build system 5101",
                BuildSystemVersion = "test build system version 5101",
                AntiVirusDatVer = "test av version 5101",
                EcmMockMasterRecordId = 8001,
                WhitelistingExclusions = new List<string> { "*test.zip", "any_*_match" },
                CodeExports =
                [
                    new CodeExportDto
                    {
                        CodeExportId = 8401,
                        BomType = "build",
                        ScmPath = "test_path_3501",
                        ScmCommit = "test_commit_3501",
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        GithubInstanceDomain = "1101.example.com",
                        GithubInstanceName = "test instance 1101",
                    },
                    new CodeExportDto
                    {
                        CodeExportId = 8402,
                        BomType = "scm",
                        ScmPath = "test_path_3501",
                        ScmCommit = "test_commit_3501",
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        GithubInstanceDomain = "1101.example.com",
                        GithubInstanceName = "test instance 1101",
                    },
                ],
                EcmDependencies =
                [
                    new EcmDependencyDto
                    {
                        BomType = "test type",
                        EcmMasterId = "2",
                        EcmProjectName = "test project",
                        EcmBuildNumber = 345,
                        EcmPackageNumber = 567,
                        EcmVersion = "100",
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        Link = "http://ecm.example.com/BTViewDetails.aspx?ID=2",
                    },
                ],
                OrbitDependencies =
                [
                    new OrbitDependencyDto
                    {
                        BomType = "test bom type 5101",
                        DependencyBuildRecordId = 3401,
                        ComponentLongName = "test component config long name 1601",
                        ComponentVersion = "test component version 1701",
                        ProductLongName = "test product long name 1501",
                        BuildNumber = "100",
                        BuildMilestone = "test milestone name 3601",
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        Link =
                            "http://client.example.com/Product/test%20product%20short%20name%201501/Builds/test%20component%20config%20short%20name%201601/test%20component%20version%201701/test%20branch/100",
                        Type = "Default",
                        WhitelistExclusions = ["*.exe"],
                    },
                ],
                SymbolTransactions = [new SymbolTransactionDto { TransactionId = "123-456-789" }],
            };

        public static IEnumerable<OrbitDependencyDto> GetOrbitDependencyDtos() =>
            [
                new OrbitDependencyDto
                {
                    BomType = "test bom type 5101",
                    DependencyBuildRecordId = 3401,
                    ComponentLongName = "test component config long name 1601",
                    ComponentVersion = "test component version 1701",
                    ProductLongName = "test product long name 1501",
                    BuildNumber = "100",
                    BuildMilestone = "test milestone name 3601",
                    TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    Link =
                        "http://client.example.com/Product/test%20product%20short%20name%201501/Builds/test%20component%20config%20short%20name%201601/test%20component%20version%201701/test%20branch/100",
                    Type = "Default",
                    WhitelistExclusions = ["*.exe"],
                },
            ];

        public static IEnumerable<EcmDependency> GetEcmDependencies() =>
            [
                new EcmDependency
                {
                    BomId = 5101,
                    BomType = "test type",
                    EcmBuildNumber = 345,
                    EcmDependencyId = 456,
                    EcmMasterId = "2",
                    EcmPackageNumber = 567,
                    EcmProjectName = "test project",
                    EcmVersion = "100",
                    TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            ];

        public static IEnumerable<EcmDependencyDto> GetEcmDependencyDtoResultList() =>
            [
                new EcmDependencyDto
                {
                    BomType = "test type",
                    EcmMasterId = "2",
                    EcmProjectName = "test project",
                    EcmBuildNumber = 345,
                    EcmPackageNumber = 567,
                    EcmVersion = "100",
                    TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    Link = "http://ecm.example.com/BTViewDetails.aspx?ID=2",
                },
            ];

        public static ArtifactoryDependency GetArtifactoryDependency(int id = 8501) =>
            new ArtifactoryDependency
            {
                Id = id,
                BomId = 5101,
                Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                Root = $"test artifacts root {id}",
            };

        public static IEnumerable<FlatArtifactoryDependency> GetFlatArtifactroryDependencies() =>
            [
                new FlatArtifactoryDependency
                {
                    ArtifactoryDependency = GetArtifactoryDependency(8501),
                    ArtifactoryDependencyFile = new ArtifactoryDependencyFile { Name = "test file 1" },
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                },
                new FlatArtifactoryDependency
                {
                    ArtifactoryDependency = GetArtifactoryDependency(8501),
                    ArtifactoryDependencyFile = new ArtifactoryDependencyFile { Name = "test file 2" },
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                },
                new FlatArtifactoryDependency
                {
                    ArtifactoryDependency = GetArtifactoryDependency(8502),
                    ArtifactoryDependencyFile = new ArtifactoryDependencyFile { Name = "test file 3" },
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                },
                new FlatArtifactoryDependency
                {
                    ArtifactoryDependency = GetArtifactoryDependency(8502),
                    ArtifactoryDependencyFile = new ArtifactoryDependencyFile { Name = "test file 4" },
                    ArtifactoryInstance = ArtifactMocks.GetArtifactoryInstance(),
                },
            ];

        public static IEnumerable<ArtifactoryDependencyDto> GetGroupedArtifactoryDependencies() =>
            [
                new ArtifactoryDependencyDto
                {
                    Id = 8501,
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    Files = new List<string> { "test file 1", "test file 2" },
                    Root = "test artifacts root 8501",
                    Url = "test url 1001",
                },
                new ArtifactoryDependencyDto
                {
                    Id = 8502,
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    Files = new List<string> { "test file 3", "test file 4" },
                    Root = "test artifacts root 8502",
                    Url = "test url 1001",
                },
            ];

        public static IEnumerable<FlatCodeExport> GetFlatGitCheckouts() =>
            [
                new FlatCodeExport
                {
                    CodeExport = new CodeExport
                    {
                        CodeExportId = 8401,
                        SourceCodeId = 3501,
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        BomType = "build",
                    },
                    GithubInstance = GithubMocks.GetInstance(),
                    SourceCode = SourceCodeMocks.GetSourceCode(),
                    QwietAiScans = [],
                },
                new FlatCodeExport
                {
                    CodeExport = new CodeExport
                    {
                        CodeExportId = 8402,
                        SourceCodeId = 3501,
                        TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        BomType = "scm",
                    },
                    GithubInstance = GithubMocks.GetInstance(),
                    SourceCode = SourceCodeMocks.GetSourceCode(),
                    QwietAiScans = [],
                },
            ];

        public static ExternalBomDto GetExternalBomDto() =>
            new ExternalBomDto
            {
                Name = "test product long name 1501",
                BuildRecordID = 3401,
                BuildNumber = "100.10",
                BuildMilestone = "test milestone name 3601",
                BuildSystem = "test build system 5101",
                BuildDate = "test timestamp",
                BuildScriptScmSHA = "test_commit_3501",
                SourceCodeScmSHA = new List<string> { "test_commit_3501" },
                Dependencies =
                [
                    new ExternalBomDependencyDto
                    {
                        Id = 456,
                        Source = "Ecm",
                        Name = "test project",
                        Version = "100",
                        BuildNumber = "345",
                        Link = "http://ecm.example.com/BTViewDetails.aspx?ID=2",
                    },
                    new ExternalBomDependencyDto
                    {
                        Id = 3402,
                        Source = "test build system 5101",
                        DependencyBuildRecordId = 3403,
                        Name = "test component config long name 1601",
                        Version = "test component version 1701",
                        BuildNumber = "100",
                        BuildMilestone = "test milestone name 3601",
                        Link =
                            "http://client.example.com/Product/test%20product%20short%20name%201501/Builds/test%20component%20config%20short%20name%201601/test%20component%20version%201701/test%20branch/100",
                    },
                ],
            };
    }
}

import {
  Build,
  BuildRecord,
  Coverage,
  Coverity,
  Dependencies,
  DependencyGraphData,
  InteropRecord,
  MilestoneWithActions,
  Parameter,
  Promotion,
  Protex,
  QwietAiScan,
  TestRecord,
  TestSummary,
  Verdir,
} from '../../redux/slices/build/types';

export const mock_build: Build = {
  Branch: 'master',
  BuildNumber: 1,
  BuildRecordID: 1,
  BuildResult: 'passed',
  BuildStartTime: 'yesterday',
  CodeCoverageScans: 1,
  CoverityOutstandingDefects: 1,
  Dependencies: {
    Upstream: 1,
    Downstream: 1,
  },
  InterTestOpResult: 'passed',
  MileStone: 'rtqa',
  Next: {
    Branch: 'test branch name',
    BuildNumber: '1.1',
  },
  Parameters: 1,
  Previous: {
    Branch: 'test branch name',
    BuildNumber: '1.1',
  },
  ProductId: 1,
  Promotions: 1,
  ProtexScans: 1,
  QwietAiScans: 1,
  TestingResult: 'passed',
  Type: 'BuildAndPackage',
  VerDirFailures: 1,
};

export const mock_empty_build: Build = {
  Branch: 'master',
  BuildNumber: 2,
  BuildRecordID: 2,
  BuildResult: 'passed',
  BuildStartTime: 'yesterday',
  CodeCoverageScans: 0,
  CoverityOutstandingDefects: null,
  Dependencies: {
    Upstream: 0,
    Downstream: 0,
  },
  InterTestOpResult: '',
  MileStone: 'build passed',
  Next: null,
  Parameters: 0,
  ProductId: 1,
  Previous: null,
  Promotions: 0,
  ProtexScans: 0,
  QwietAiScans: 0,
  TestingResult: '',
  Type: 'BuildAndPackage',
  VerDirFailures: null,
};

export const mock_build_record: BuildRecord = {
  AvScanDatVersion: 'test av scan version',
  AvScanError: 'test av scan error',
  AVScanStatus: 'Failed',
  ArtifactoryBuildURL: 'http://artifactory.example.com/',
  ArtifactoryServer: 'test artifactory server',
  ArtifactoryURL: 'http://artifactory.example.com/',
  ArtifactsRoot: 'test artifacts root',
  Branch: 'test branch',
  BugTrackingComponents: 'test bug tracking components',
  BugTrackingProjectName: 'test bug tracking project name',
  BugTrackingProjectVersion: 'test bug tracking project version',
  BuildArtifactFileshare: {
    FullPath: 'test full path',
  },
  BuildComment: 'test build comment',
  BuildMilestone: 'test build milestone',
  BuildNumber: 1,
  BuildRecordID: 1,
  BuildResult: 'test build result',
  BuildSteps: [
    {
      BuildRecordId: 1,
      StepName: 'test step name 1',
      BuildStepId: 1,
      StepResult: 'SUCCESS',
      TimeStamp: '2020-02-02',
    },
    {
      BuildRecordId: 1,
      StepName: 'test step name 2',
      BuildStepId: 2,
      StepResult: 'FAILED',
      TimeStamp: '2020-02-02',
    },
  ],
  BuildSystem: 'test build system',
  BuildSystemJobName: 'test build system job name',
  BuildSystemNumber: 1,
  BuildSystemVersion: 'test build system version',
  BuildURL: 'http://jenkins.example.com/',
  ComponentID: 1,
  ComponentName: 'test component name',
  ComponentVersion: 'test component version',
  KickOffComment: 'test kick off comment',
  PackageNumber: 'test package number',
  PackageType: 'test package type',
  ProductID: 1,
  PromotionState: 1,
  RetainPermanently: 0,
  Timestamp: 'test timestamp',
  Type: 'test type',
  UserInfo: 'test user info',
  WhitelistingStatus: 'test whitelisting status',
  isRetainable: true,
};

export const mock_empty_build_record: BuildRecord = {
  ...mock_build_record,
  ArtifactoryBuildURL: '',
  ArtifactoryServer: '',
  ArtifactoryURL: '',
  ArtifactsRoot: '',
  AVScanStatus: '',
  BugTrackingComponents: '',
  BugTrackingProjectName: '',
  BugTrackingProjectVersion: '',
  BuildArtifactFileshare: {
    FullPath: '',
  },
  BuildComment: '',
  BuildNumber: 2,
  BuildRecordID: 2,
  BuildSteps: [],
  KickOffComment: '',
  UserInfo: '',
  WhitelistingStatus: '',
};

export const mock_parameters: Parameter[] = [
  {
    Name: 'test parameter name 1',
    Value: 'tests parameter value 1',
  },
  {
    Name: 'test parameter name 2',
    Value: 'tests parameter value 2',
  },
];

export const mock_promotions: Promotion[] = [
  {
    Actions: [],
    BuildMilestonesRecordId: 1,
    BuildRecordId: 1,
    Comment: 'test comment 1',
    NewBuildMilestone: 'test milestone 1',
    PreviousBuildMilestone: 'test milestone 2',
    Timestamp: '2020-02-02T00:01',
    Username: 'test username',
  },
  {
    Actions: [
      {
        Build: {
          Branch: 'test branch',
          Build: 1,
          Package: null,
          BuildRecordId: 1,
          ComponentLongName: 'test component 1',
          ComponentShortName: 'test_component_1',
          ProductLongName: 'test product 1',
          ProductShortName: 'test_product_1',
          Version: '1.0.0',
        },
        Message: 'test message 1',
        Name: 'test name 1',
        Timestamp: '2020-02-02',
        Type: 'Info',
      },
      {
        Build: {
          Branch: 'test branch',
          Build: 2,
          Package: null,
          BuildRecordId: 2,
          ComponentLongName: 'test component 2',
          ComponentShortName: 'test_component_2',
          ProductLongName: 'test product 2',
          ProductShortName: 'test_product_2',
          Version: '2.0.0',
        },
        Message: 'test message 1',
        Name: 'test name 1',
        Timestamp: '2020-02-02T00:02',
        Type: 'Warning',
      },
    ],
    BuildMilestonesRecordId: 2,
    BuildRecordId: 1,
    Comment: 'test comment 2',
    NewBuildMilestone: 'test milestone 1',
    PreviousBuildMilestone: 'test milestone 2',
    Timestamp: '2020-02-02',
    Username: 'test username',
  },
  {
    Actions: [
      {
        Build: {
          Branch: 'test branch',
          Build: 2,
          Package: null,
          BuildRecordId: 2,
          ComponentLongName: 'test component 2',
          ComponentShortName: 'test_component_2',
          ProductLongName: 'test product 2',
          ProductShortName: 'test_product_2',
          Version: '2.0.0',
        },
        Message: 'test message 1',
        Name: 'test name 1',
        Timestamp: '2020-02-02',
        Type: 'Error',
      },
    ],
    BuildMilestonesRecordId: 3,
    BuildRecordId: 1,
    Comment: 'test comment 3',
    NewBuildMilestone: 'test milestone 1',
    PreviousBuildMilestone: 'test milestone 2',
    Timestamp: '2020-02-02T00:03',
    Username: 'test username',
  },
  {
    Actions: [
      {
        Build: {
          Branch: 'test branch',
          Build: 1,
          Package: null,
          BuildRecordId: 1,
          ComponentLongName: 'test component 1',
          ComponentShortName: 'test_component_1',
          ProductLongName: 'test product 1',
          ProductShortName: 'test_product_1',
          Version: '1.0.0',
        },
        Message: 'test message 1',
        Name: 'test name 1',
        Timestamp: '2020-02-02',
        Type: 'Info',
      },
      {
        Build: {
          Branch: 'test branch',
          Build: 2,
          Package: null,
          BuildRecordId: 2,
          ComponentLongName: 'test component 2',
          ComponentShortName: 'test_component_2',
          ProductLongName: 'test product 2',
          ProductShortName: 'test_product_2',
          Version: '2.0.0',
        },
        Message: 'test message 1',
        Name: 'test name 1',
        Timestamp: '2020-02-02',
        Type: 'Info',
      },
    ],
    BuildMilestonesRecordId: 4,
    BuildRecordId: 1,
    Comment: 'test comment 4',
    NewBuildMilestone: 'test milestone 1',
    PreviousBuildMilestone: 'test milestone 2',
    Timestamp: '2020-02-02T00:04',
    Username: 'test username',
  },
];

export const mock_milestones: MilestoneWithActions[] = [
  {
    BuildMileStoneId: 1,
    BuildMilestoneName: 'test milestone 1',
    BuildMileStoneLevel: 1,
    PromotionState: 1,
    Actions: [],
  },
  {
    BuildMileStoneId: 2,
    BuildMilestoneName: 'test milestone 2',
    BuildMileStoneLevel: 2,
    PromotionState: 2,
    Actions: [
      {
        Id: 1,
        Name: 'test milestone action name 1',
        Description: 'test milestone action description 1',
        MinPromotionState: 1,
      },
      {
        Id: 2,
        Name: 'tag github',
        Description: 'test milestone action description 2',
        MinPromotionState: 2,
      },
    ],
  },
];

export const mock_upstream_dependencies: Dependencies = {
  ArtifactoryDependencies: [],
  EcmDependencies: [],
  OrbitDependencies: [],
  UpstreamOrbitDependencies: [
    {
      BuildMilestone: 'test milestone 1',
      BuildNumber: '123',
      ComponentLongName: 'test component 1',
      ComponentVersion: '1.0.0',
      DependencyBuildRecordId: 1,
      Link: 'http://orbit.example.com/',
      ProductLongName: 'test product 1',
      TimeStamp: '2020-02-02',
      Type: 'test type',
    },
  ],
  GitCheckouts: [],
};

export const mock_downstream_dependencies: Dependencies = {
  ArtifactoryDependencies: [],
  EcmDependencies: [],
  OrbitDependencies: [
    {
      BuildMilestone: 'test milestone 1',
      BuildNumber: '123',
      ComponentLongName: 'test component 1',
      ComponentVersion: '1.0.0',
      DependencyBuildRecordId: 1,
      Link: 'http://orbit.example.com/',
      ProductLongName: 'test product 2',
      TimeStamp: '2020-02-02',
      Type: 'test type',
    },
  ],
  UpstreamOrbitDependencies: [],
  GitCheckouts: [],
};

export const mock_artifactory_dependencies: Dependencies = {
  ArtifactoryDependencies: [
    {
      Files: ['foo.exe'],
      Id: 1,
      Root: 'test root',
      Timestamp: '2020-02-02',
      Url: 'http://artifactory.example.com/',
    },
  ],
  EcmDependencies: [],
  OrbitDependencies: [],
  UpstreamOrbitDependencies: [],
  GitCheckouts: [],
};

export const mock_ecm_dependencies: Dependencies = {
  ArtifactoryDependencies: [],
  EcmDependencies: [
    {
      EcmBuildNumber: 1,
      EcmMasterId: '123',
      EcmPackageNumber: 1,
      EcmProjectName: 'test ecm project',
      EcmVersion: 'test ecm version',
      Link: 'http://ecm.example.com',
      TimeStamp: '2020-02-02',
    },
  ],
  OrbitDependencies: [],
  UpstreamOrbitDependencies: [],
  GitCheckouts: [],
};

export const mock_git_dependencies: Dependencies = {
  ArtifactoryDependencies: [],
  EcmDependencies: [],
  OrbitDependencies: [],
  UpstreamOrbitDependencies: [],
  GitCheckouts: [
    {
      CodeExportId: 1,
      Branch: 'master',
      GithubInstanceName: 'test github instance',
      Hash: 'test hash',
      Path: 'test path',
      Url: 'http://github.example.com/',
      QwietAIScans: [
        {
          AppName: 'test app name',
          Id: 123,
          Url: 'https://shitfleft.example.com',
          Location: 'test location',
          Timestamp: '2022-02-02T02:02:02.000Z',
          Branch: 'master',
          SourceCode: null,
        },
      ],
    },
  ],
};

export const mock_all_dependencies: Dependencies = {
  ArtifactoryDependencies: mock_artifactory_dependencies.ArtifactoryDependencies,
  EcmDependencies: mock_ecm_dependencies.EcmDependencies,
  OrbitDependencies: mock_downstream_dependencies.OrbitDependencies,
  UpstreamOrbitDependencies: mock_upstream_dependencies.UpstreamOrbitDependencies,
  GitCheckouts: mock_git_dependencies.GitCheckouts,
};

export const mock_dependency_graph: DependencyGraphData = {
  depth: 2,
  nodes: [],
  edges: [[1, 1]],
  groups: ['test group'],
  tooltips: ['test tooltip'],
  urls: ['http://dependency.example.com'],
  legend: [
    {
      group: 'test group',
      color: 'red',
    },
  ],
};

export const mock_coverage: Coverage[] = [
  {
    BuildRecordId: 1,
    CodeCoverageResultId: 1,
    CoverageTool: 'test coverage tool name',
    CoverageToolVersion: 'test coverage tool version',
    CoverageType: 'test coverage type',
    DecisionCoverage: 1,
    FunctionCoverage: 1,
    URL: 'http://coverage.example.com/',
    UncoveredDecision: 1,
    UncoveredFunctions: 1,
  },
];

export const mock_coverity: Coverity[] = [
  {
    BuildRecordId: 1,
    BuildTarget: 'test coverity target',
    CoverityResultId: 1,
    DefectsList: [
      {
        Category: 'test category 1',
        Cid: 1,
        Classification: 'test classification 1',
        File: 'test file 1',
        Impact: 'test impact 1',
        Severity: 'test severity 1',
        Type: 'test type 1',
      },
      {
        Category: 'test category 2',
        Cid: 2,
        Classification: 'test classification 2',
        File: 'test file 2',
        Impact: 'test impact 2',
        Severity: 'test severity 2',
        Type: 'test type 2',
      },
    ],
    Duration: '1 minute',
    FilesAnalyzed: 1,
    FunctionsAnalyzed: 1,
    NewDefectsFound: 1,
    OutstandingDefectsFound: 1,
    PathsAnalyzed: 1,
    TotalLOCAnalyzed: 1,
    URL: 'http://coverity.example.com/',
  },
];

export const mock_protex: Protex[] = [
  {
    BuildRecordID: 1,
    DiscoveredComponents: 1,
    FilesAnalyzed: 1,
    FilesSkipped: 1,
    LicenseViolations: 1,
    NoDiscoveries: 1,
    PendingID: 1,
    PendingReview: 1,
    ProjectID: 'test protex project',
    RepoScanned: 'test protex repo',
    TotalComponents: 1,
    TotalLicenses: 1,
    URL: 'http://protex.example.com/',
  },
];

export const mock_qwiet: QwietAiScan[] = [
  {
    AppName: 'test app name 1',
    Id: 123,
    Url: 'http://shiftleft.example.com/1/',
    Location: 'test location 1',
    SourceCode: {
      GithubInstanceName: 'test github instance',
      Id: 234,
      Hash: '1234567890123456789012',
      Path: 'test scm path',
      Url: 'https://github.example.com/',
    },
    Timestamp: '2020-02-02T02:02:02.002Z',
    Branch: 'test branch 1',
  },
  {
    AppName: 'test app name 2',
    Id: 234,
    Url: 'http://shiftleft.example.com/2/',
    Location: 'test location 2',
    SourceCode: null,
    Timestamp: '2020-03-03T03:03:03.003Z',
    Branch: 'test branch 2',
  },
];

export const mock_verdir: Verdir[] = [
  {
    BuildRecordId: 1,
    FailureCount: 1,
    FailureList: [
      {
        Error: 'test verdir error',
        FilePath: 'test file path',
        VerDirFailureId: 1,
        VerDirId: 2,
      },
    ],
    FilesAnalyzed: 1,
    Status: 'test verdir status',
  },
];

export const mock_test_records: TestRecord[] = [
  {
    Architecture: 'test architecture 1',
    BuildRecordId: 1,
    Platform: 'test platform 1',
    Result: 'Failed',
    TestRecordId: 1,
    TestSuites: [
      {
        TestCaseResults: [
          {
            Name: 'test case name 1',
            Result: 'Pass',
            TestResultId: 0,
          },
          {
            Name: 'test case name 2',
            Result: 'Skip',
            TestResultId: 0,
          },
          {
            Name: 'test case name 3',
            Result: 'Fail',
            TestResultId: 0,
          },
        ],
        TestRecordId: 1,
        TestSuiteId: 0,
        TestSuiteName: 'test suite name 1',
        Result: 'test result 1',
        Passed: 0,
        Pending: 0,
        Failed: 0,
        Skipped: 0,
        TotalTests: 3,
        TotalNumberOfTests: 3,
      },
      {
        TestCaseResults: [
          {
            Name: 'test case name 4',
            Result: 'Skip',
            TestResultId: 0,
          },
          {
            Name: 'test case name 5',
            Result: 'Skip',
            TestResultId: 0,
          },
        ],
        TestRecordId: 1,
        TestSuiteId: 0,
        TestSuiteName: 'test suite name 2',
        Result: 'test result 2',
        Passed: 0,
        Pending: 0,
        Failed: 0,
        Skipped: 0,
        TotalTests: 2,
        TotalNumberOfTests: 2,
      },
      {
        TestCaseResults: [
          {
            Name: 'test case name 6',
            Result: 'Pending',
            TestResultId: 0,
          },
          {
            Name: 'test case name 7',
            Result: 'Pass',
            TestResultId: 0,
          },
        ],
        TestRecordId: 1,
        TestSuiteId: 0,
        TestSuiteName: 'test suite name 3',
        Result: 'Success',
        Passed: 0,
        Pending: 0,
        Failed: 0,
        Skipped: 0,
        TotalTests: 2,
        TotalNumberOfTests: 2,
      },
      {
        TestCaseResults: [],
        TestRecordId: 1,
        TestSuiteId: 0,
        TestSuiteName: 'test suite name 4',
        Result: 'Unknown',
        Passed: 0,
        Pending: 0,
        Failed: 0,
        Skipped: 0,
        TotalTests: 0,
        TotalNumberOfTests: 0,
      },
    ],
    TestType: 'test type 1',
    URL: 'http://test.example.com/1/',
  },
  {
    Architecture: 'test architecture 1',
    BuildRecordId: 1,
    Platform: 'test platform 1',
    Result: 'Passed',
    TestRecordId: 1,
    TestSuites: [],
    TestType: 'test type 2',
    URL: 'http://test.example.com/2/',
  },
  {
    Architecture: 'test architecture 1',
    BuildRecordId: 1,
    Platform: 'test platform 1',
    Result: 'Unknown',
    TestRecordId: 1,
    TestSuites: [],
    TestType: 'test type 3',
    URL: 'http://test.example.com/3/',
  },
];

export const mock_test_summary: TestSummary[] = [
  { Failed: 1, Passed: 1, Pending: 1, Skipped: 0, TotalTests: 3, Type: 'records' },
  { Failed: 1, Passed: 1, Pending: 1, Skipped: 1, TotalTests: 4, Type: 'suites' },
  { Failed: 1, Passed: 2, Pending: 1, Skipped: 3, TotalTests: 7, Type: 'cases' },
];

export const mock_interop_records: InteropRecord[] = [
  {
    Architecture: 'test architecture 1',
    Id: 1,
    Platform: 'test platform 1',
    Result: 'Failed',
    Suites: [
      {
        Id: 456,
        Name: 'test suite 1',
        Result: 'Passed',
        Passed: 1,
        Pending: 0,
        Failed: 1,
        Skipped: 0,
        TotalTests: 100,
      },
      {
        Id: 789,
        Name: 'test suite 2',
        Result: 'Failed',
        Passed: 10,
        Pending: 0,
        Failed: 10,
        Skipped: 0,
        TotalTests: 20,
      },
    ],
    Type: 'test type 1',
    URL: 'http://interop.example.com/1/',
  },
  {
    Architecture: 'test architecture 1',
    Id: 2,
    Platform: 'test platform 1',
    Result: 'Passed',
    Suites: [],
    Type: 'test type 2',
    URL: 'http://interop.example.com/2/',
  },
  {
    Architecture: 'test architecture 1',
    Id: 3,
    Platform: 'test platform 1',
    Result: 'Unknown',
    Suites: [
      {
        Id: 789,
        Name: 'DUMMY',
        Result: '',
        Passed: 10,
        Pending: 0,
        Failed: 10,
        Skipped: 0,
        TotalTests: 20,
      },
    ],
    Type: 'test type 3',
    URL: 'http://interop.example.com/3/',
  },
];

export const mock_interop_summary: TestSummary[] = [
  { Failed: 1, Passed: 1, Pending: 1, Skipped: 0, TotalTests: 3, Type: 'records' },
  { Failed: 1, Passed: 1, Pending: 1, Skipped: 0, TotalTests: 3, Type: 'suites' },
  { Failed: 21, Passed: 21, Pending: 98, Skipped: 0, TotalTests: 140, Type: 'cases' },
];

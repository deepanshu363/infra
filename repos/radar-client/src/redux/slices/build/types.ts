import { BuildRouteParams } from '../../../hooks/useRouteParams';
import { Fetch } from '../../helpers/types';
import { SeriesNetworkgraphNodesOptions } from 'highcharts';

export type BuildState = {
  // the product, component and version of the build
  location: BuildRouteParams | null;
  // global flag, true if anything is fetching
  fetching: boolean;
  // whether a build is being retained
  retainingBuild: boolean;
  // whether an av scan is being re-scheduled
  reschedulingAvScan: boolean;
  // whether the milestone is being updated
  updatingMilestone: boolean;
  // high level report, it's the first piece of data to be loaded
  report: Fetch<Build>;
  // the build record, second piece of data to be loaded
  record: Fetch<BuildRecord>;
  // kpis, etc
  coverage: Fetch<Coverage[]>;
  coverity: Fetch<Coverity[]> & { selected: number };
  dependencies: Fetch<Dependencies> & { selected: keyof Dependencies | 'Graph' };
  graph: Fetch<DependencyGraphData> & { depth: number; ready: boolean };
  interop: Fetch<InteropRecord[]> & {
    summary: TestSummary[];
    chart: TestSummary['Type'];
    selected: number;
  };
  milestoneForm: {
    BuildMilestone: string;
    Comment: string;
    TagGithub: boolean;
    CustomTag: string;
  };
  milestones: Fetch<MilestoneWithActions[]>;
  parameters: Fetch<Parameter[]>;
  promotions: Fetch<Promotion[]>;
  protex: Fetch<Protex[]>;
  qwietAi: Fetch<QwietAiScan<SourceCode>[]>;
  tests: Fetch<TestRecord[]> & {
    summary: TestSummary[];
    chart: TestSummary['Type'];
    selected: number;
  };
  verdir: Fetch<Verdir>;
};

export type TestCounts = {
  Passed: number;
  Pending: number;
  Failed: number;
  Skipped: number;
  TotalTests: number;
};

export type TestSummary = TestCounts & {
  Type: 'records' | 'suites' | 'cases';
};

export type InteropRecord = {
  Architecture: string;
  Id: number;
  Platform: string;
  Result: string;
  Suites: InteropSuite[];
  Type: string;
  URL: string;
};

export type InteropSuite = TestCounts & {
  Id: number;
  Name: string;
  Result: string;
};

export type TestRecord = {
  Architecture: string;
  BuildRecordId: number;
  Platform: string;
  Result: string;
  TestRecordId: number;
  TestSuites: TestSuite[];
  TestType: string;
  URL: string;
};

export type TestSuite = TestCounts & {
  TestCaseResults: TestCase[];
  TestRecordId: number;
  TestSuiteId: number;
  TestSuiteName: string;
  TotalNumberOfTests: number;
  Result: string;
};

export type TestCase = {
  Name: string;
  Result: string;
  TestResultId: number;
};

export type Coverity = {
  BuildRecordId: number;
  BuildTarget: string;
  CoverityResultId: number;
  DefectsList: CoverityDefect[];
  Duration: string;
  FilesAnalyzed: number;
  FunctionsAnalyzed: number;
  NewDefectsFound: number;
  OutstandingDefectsFound: number;
  PathsAnalyzed: number;
  TotalLOCAnalyzed: number;
  URL: string;
};

export type CoverityDefect = {
  Category: string;
  Cid: number;
  Classification: string;
  File: string;
  Impact: string;
  Severity: string;
  Type: string;
};

export type Verdir = {
  BuildRecordId: number;
  FailureCount: number;
  FailureList: VerdirFailure[];
  FilesAnalyzed: number;
  Status: string;
};

export type VerdirFailure = {
  Error: string;
  FilePath: string;
  VerDirFailureId: number;
  VerDirId: number;
};

export type Protex = {
  BuildRecordID: number;
  DiscoveredComponents: number;
  FilesAnalyzed: number;
  FilesSkipped: number;
  LicenseViolations: number;
  NoDiscoveries: number;
  PendingID: number;
  PendingReview: number;
  ProjectID: string;
  RepoScanned: string;
  TotalComponents: number;
  TotalLicenses: number;
  URL: string;
};

export type Coverage = {
  BuildRecordId: number;
  CodeCoverageResultId: number;
  CoverageTool: string;
  CoverageToolVersion: string;
  CoverageType: string;
  DecisionCoverage: number;
  FunctionCoverage: number;
  URL: string;
  UncoveredDecision: number;
  UncoveredFunctions: number;
};

export type Action = {
  Build: {
    Branch: string;
    Build: number;
    BuildRecordId: number;
    ComponentLongName: string;
    ComponentShortName: string;
    Package: null | number;
    ProductLongName: string;
    ProductShortName: string;
    Version: string;
  };
  Message: string;
  Name: string;
  Timestamp: string;
  Type: 'Info' | 'Error' | 'Warning';
};

export type Promotion = {
  Actions: Action[];
  BuildMilestonesRecordId: number;
  BuildRecordId: number;
  Comment: string;
  NewBuildMilestone: string;
  PreviousBuildMilestone: string;
  Timestamp: string;
  Username: string;
};

export type BuildStep = {
  BuildRecordId: number;
  BuildStepId: number;
  StepName: string;
  StepResult: string;
  TimeStamp: string;
};

export type BuildRecord = {
  AVScanStatus: string;
  AvScanError: string;
  AvScanDatVersion: string;
  ArtifactoryBuildURL: string;
  ArtifactoryServer: string;
  ArtifactoryURL: string;
  ArtifactsRoot: string;
  Branch: string;
  BugTrackingComponents: string;
  BugTrackingProjectName: string;
  BugTrackingProjectVersion: string;
  BuildArtifactFileshare: {
    FullPath: string;
  };
  BuildComment: string;
  BuildMilestone: string;
  BuildNumber: number;
  BuildRecordID: number;
  BuildResult: string;
  BuildSteps: BuildStep[];
  BuildSystem: string;
  BuildSystemJobName: string;
  BuildSystemNumber: number;
  BuildSystemVersion: string;
  BuildURL: string;
  ComponentID: number;
  ComponentName: string;
  ComponentVersion: string;
  KickOffComment: string;
  PackageNumber: string;
  PackageType: string;
  ProductID: number;
  PromotionState: number;
  RetainPermanently: number;
  Timestamp: string;
  Type: string;
  UserInfo: string;
  WhitelistingStatus: string;
  isRetainable: boolean;
};

export type Parameter = {
  Name: string;
  Value: string;
};

export type BuildLink = null | {
  Branch: string;
  // can contain the package number.
  // e.g.: "123.234"
  BuildNumber: string;
};

export type Build = {
  Branch: string;
  BuildNumber: number;
  BuildRecordID: number;
  BuildResult: string;
  BuildStartTime: string;
  CodeCoverageScans: number;
  CoverityOutstandingDefects: number | null;
  Dependencies: {
    Upstream: number;
    Downstream: number;
  };
  InterTestOpResult: string;
  MileStone: string;
  Next: BuildLink;
  Parameters: number;
  Previous: BuildLink;
  ProductId: number;
  Promotions: number;
  ProtexScans: number;
  QwietAiScans: number;
  TestingResult: string;
  Type: 'Default' | 'Build' | 'Package' | 'BuildAndPackage';
  VerDirFailures: number | null;
};

export type Dependencies = {
  ArtifactoryDependencies: ArtifactoryDependency[];
  EcmDependencies: EcmDependency[];
  OrbitDependencies: OrbitDependency[];
  UpstreamOrbitDependencies: OrbitDependency[];
  GitCheckouts: GitCheckout[];
};

export type ArtifactoryDependency = {
  Files: string[];
  Id: number;
  Root: string;
  Timestamp: string;
  Url: string;
};

export type EcmDependency = {
  EcmBuildNumber: number;
  EcmMasterId: string;
  EcmPackageNumber: number;
  EcmProjectName: string;
  EcmVersion: string;
  Link: string;
  TimeStamp: string;
};

export type OrbitDependency = {
  BuildMilestone: string;
  BuildNumber: string;
  ComponentLongName: string;
  ComponentVersion: string;
  DependencyBuildRecordId: number;
  Link: string;
  ProductLongName: string;
  TimeStamp: string;
  Type: string;
};

export type GitCommit = {
  GithubInstanceName: string;
  Hash: string;
  Path: string;
  Url: string;
};

export type SourceCode = GitCommit & {
  Id: number;
};

export type QwietAiScan<T = SourceCode> = {
  AppName: string;
  Id: number;
  Branch?: string;
  Url: string;
  Location: string;
  Timestamp: string;
  SourceCode: T | null;
};

export type GitCheckout = GitCommit & {
  Branch: string | null;
  CodeExportId: number;
  QwietAIScans: QwietAiScan<null>[];
};

export type DependencyGraphEdge = {
  From: number;
  To: number;
};

export type DependencyGraphNode = {
  id: number;
  group: string;
  link: string;
  BuildRecordId: number;
  NodeTitle: string;
  BuildNumber?: string;
  PackageNumber?: string;
  BuildMilestone?: string;
  ProjectName?: string;
  Version?: string;
};

type LegendEntry = {
  group: string;
  color: string;
};

export type DependencyGraphData = {
  depth: number;
  nodes: SeriesNetworkgraphNodesOptions[];
  edges: [number, number][];
  groups: string[];
  tooltips: string[];
  urls: string[];
  legend: LegendEntry[];
};

export type BuildArtifactoryDependency = {
  Id: number;
  Url: string;
  Root: string;
  Files: string[];
  Timestamp: string;
};

export type MilestoneAction = {
  Id: number;
  Name: string;
  Description: string;
  MinPromotionState: number;
};

export type MilestoneWithActions = {
  BuildMileStoneId: number;
  BuildMilestoneName: string;
  BuildMileStoneLevel: number;
  PromotionState: number;
  Actions: MilestoneAction[];
};

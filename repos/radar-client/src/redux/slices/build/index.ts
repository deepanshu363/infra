import {
  Action,
  Build,
  BuildRecord,
  BuildState,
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
} from './types';
import { BuildRouteParams } from '../../../hooks/useRouteParams';
import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import {
  addInteropSuiteCounts,
  addTestSuiteCounts,
  getInteropSummary,
  getTestSummary,
  sortMilestones,
  sortPromotions,
} from './helpers';

export const initialState: BuildState = {
  location: null,
  fetching: false,
  retainingBuild: false,
  reschedulingAvScan: false,
  updatingMilestone: false,
  report: {
    fetching: false,
    error: '',
    data: {
      Branch: '',
      BuildNumber: 0,
      BuildRecordID: 0,
      BuildResult: '',
      BuildStartTime: '',
      CodeCoverageScans: 0,
      CoverityOutstandingDefects: null,
      Dependencies: {
        Upstream: 0,
        Downstream: 0,
      },
      InterTestOpResult: '',
      MileStone: '',
      Next: null,
      Parameters: 0,
      Previous: null,
      ProductId: 0,
      Promotions: 0,
      ProtexScans: 0,
      QwietAiScans: 0,
      TestingResult: '',
      Type: 'Default',
      VerDirFailures: null,
    },
  },
  record: {
    fetching: false,
    error: '',
    data: {
      AvScanDatVersion: '',
      AvScanError: '',
      AVScanStatus: '',
      ArtifactoryBuildURL: '',
      ArtifactoryServer: '',
      ArtifactoryURL: '',
      ArtifactsRoot: '',
      Branch: '',
      BugTrackingComponents: '',
      BugTrackingProjectName: '',
      BugTrackingProjectVersion: '',
      BuildArtifactFileshare: {
        FullPath: '',
      },
      BuildComment: '',
      BuildMilestone: '',
      BuildNumber: 0,
      BuildRecordID: 0,
      BuildResult: '',
      BuildSteps: [],
      BuildSystem: '',
      BuildSystemJobName: '',
      BuildSystemNumber: 0,
      BuildSystemVersion: '',
      BuildURL: '',
      ComponentID: 0,
      ComponentName: '',
      ComponentVersion: '',
      KickOffComment: '',
      PackageNumber: '',
      PackageType: '',
      ProductID: 0,
      PromotionState: 0,
      RetainPermanently: 0,
      Timestamp: '',
      Type: '',
      UserInfo: '',
      WhitelistingStatus: '',
      isRetainable: false,
    },
  },
  parameters: {
    fetching: false,
    error: '',
    data: [],
  },
  promotions: {
    fetching: false,
    error: '',
    data: [],
  },
  milestones: {
    fetching: false,
    error: '',
    data: [],
  },
  dependencies: {
    fetching: false,
    error: '',
    data: {
      ArtifactoryDependencies: [],
      EcmDependencies: [],
      OrbitDependencies: [],
      UpstreamOrbitDependencies: [],
      GitCheckouts: [],
    },
    selected: 'UpstreamOrbitDependencies',
  },
  graph: {
    ready: false,
    fetching: false,
    error: '',
    data: {
      depth: 1,
      edges: [],
      groups: [],
      legend: [],
      nodes: [],
      tooltips: [],
      urls: [],
    },
    depth: 1,
  },
  coverage: {
    fetching: false,
    error: '',
    data: [],
  },
  coverity: {
    fetching: false,
    error: '',
    data: [],
    selected: 0,
  },
  protex: {
    fetching: false,
    error: '',
    data: [],
  },
  qwietAi: {
    fetching: false,
    error: '',
    data: [],
  },
  verdir: {
    fetching: false,
    error: '',
    data: {
      BuildRecordId: 0,
      FailureCount: 0,
      FailureList: [],
      FilesAnalyzed: 0,
      Status: '',
    },
  },
  interop: {
    fetching: false,
    error: '',
    data: [],
    summary: [],
    chart: 'cases',
    selected: 0,
  },
  tests: {
    fetching: false,
    error: '',
    data: [],
    summary: [],
    chart: 'cases',
    selected: 0,
  },
  milestoneForm: {
    BuildMilestone: '',
    Comment: '',
    TagGithub: false,
    CustomTag: '',
  },
};

/**
 * Updates the global fetching flag in the state
 *
 * @param state The updated state
 */
const fetching = (state: BuildState) => {
  state.fetching = Object.values(state).some(prop => {
    if (typeof prop === 'object' && prop !== null && 'fetching' in prop) {
      return prop.fetching;
    } else {
      return false;
    }
  });
};

export const slice = createSlice({
  name: 'build',
  initialState,
  reducers: {
    FETCH_BUILD: (state, action: PayloadAction<BuildRouteParams>) => {
      state.report.fetching = true;
      state.report.error = '';
      state.location = action.payload;
      fetching(state);
    },
    FETCH_BUILD_FULFILLED: (state, action: PayloadAction<Build>) => {
      state.report.fetching = false;
      state.report.data = action.payload;
    },
    FETCH_BUILD_REJECTED: (state, action: PayloadAction<string>) => {
      state.report.fetching = false;
      state.report.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_RECORD: state => {
      state.record.fetching = true;
      state.record.error = '';
      fetching(state);
    },
    FETCH_BUILD_RECORD_FULFILLED: (state, action: PayloadAction<BuildRecord>) => {
      state.record.fetching = false;
      state.record.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_RECORD_REJECTED: (state, action: PayloadAction<string>) => {
      state.record.fetching = false;
      state.record.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_PARAMETERS: state => {
      state.parameters.fetching = true;
      state.parameters.error = '';
      fetching(state);
    },
    FETCH_BUILD_PARAMETERS_FULFILLED: (state, action: PayloadAction<Parameter[]>) => {
      state.parameters.fetching = false;
      state.parameters.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_PARAMETERS_REJECTED: (state, action: PayloadAction<string>) => {
      state.parameters.fetching = false;
      state.parameters.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_PROMOTIONS: state => {
      state.promotions.fetching = true;
      state.promotions.error = '';
      fetching(state);
    },
    FETCH_BUILD_PROMOTIONS_FULFILLED: (state, action: PayloadAction<Promotion[]>) => {
      state.promotions.fetching = false;
      state.promotions.data = sortPromotions(action.payload);
      fetching(state);
    },
    FETCH_BUILD_PROMOTIONS_REJECTED: (state, action: PayloadAction<string>) => {
      state.promotions.fetching = false;
      state.promotions.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_MILESTONES: state => {
      state.milestones.fetching = true;
      state.milestones.error = '';
      fetching(state);
    },
    FETCH_BUILD_MILESTONES_FULFILLED: (state, action: PayloadAction<MilestoneWithActions[]>) => {
      state.milestones.fetching = false;
      state.milestones.data = sortMilestones(action.payload);
      fetching(state);
    },
    FETCH_BUILD_MILESTONES_REJECTED: (state, action: PayloadAction<string>) => {
      state.milestones.fetching = false;
      state.milestones.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_DEPENDENCIES: state => {
      state.dependencies.fetching = true;
      state.dependencies.error = '';
      fetching(state);
    },
    FETCH_BUILD_DEPENDENCIES_FULFILLED: (state, action: PayloadAction<Dependencies>) => {
      state.dependencies.fetching = false;
      state.dependencies.data = action.payload;
      // Select a tab that has some data in it
      if (action.payload.UpstreamOrbitDependencies.length > 0) {
        state.dependencies.selected = 'UpstreamOrbitDependencies';
      } else if (action.payload.OrbitDependencies.length > 0) {
        state.dependencies.selected = 'OrbitDependencies';
      } else if (action.payload.ArtifactoryDependencies.length > 0) {
        state.dependencies.selected = 'ArtifactoryDependencies';
      } else if (action.payload.EcmDependencies.length > 0) {
        state.dependencies.selected = 'EcmDependencies';
      } else if (action.payload.GitCheckouts.length > 0) {
        state.dependencies.selected = 'GitCheckouts';
      }
      fetching(state);
    },
    FETCH_BUILD_DEPENDENCIES_REJECTED: (state, action: PayloadAction<string>) => {
      state.dependencies.fetching = false;
      state.dependencies.error = action.payload;
      fetching(state);
    },
    SET_SELECTED_DEPENDENCIES: (state, action: PayloadAction<keyof Dependencies | 'Graph'>) => {
      state.dependencies.selected = action.payload;
    },
    FETCH_BUILD_GRAPH: state => {
      state.graph.fetching = true;
      state.graph.error = '';
      fetching(state);
    },
    FETCH_BUILD_GRAPH_FULFILLED: (state, action: PayloadAction<DependencyGraphData>) => {
      state.graph.ready = true;
      state.graph.fetching = false;
      state.graph.data = action.payload;
      if (state.graph.depth > action.payload.depth) {
        state.graph.depth = action.payload.depth;
      }
      fetching(state);
    },
    FETCH_BUILD_GRAPH_REJECTED: (state, action: PayloadAction<string>) => {
      state.graph.fetching = false;
      state.graph.error = action.payload;
      fetching(state);
    },
    DECREASE_GRAPH_DEPTH: state => {
      if (state.graph.depth > 1) {
        state.graph.depth--;
      }
    },
    INCREASE_GRAPH_DEPTH: state => {
      state.graph.depth++;
    },
    FETCH_BUILD_COVERAGE: state => {
      state.coverage.fetching = true;
      state.coverage.error = '';
      fetching(state);
    },
    FETCH_BUILD_COVERAGE_FULFILLED: (state, action: PayloadAction<Coverage[]>) => {
      state.coverage.fetching = false;
      state.coverage.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_COVERAGE_REJECTED: (state, action: PayloadAction<string>) => {
      state.coverage.fetching = false;
      state.coverage.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_COVERITY: state => {
      state.coverity.selected = 0;
      state.coverity.fetching = true;
      state.coverity.error = '';
      fetching(state);
    },
    FETCH_BUILD_COVERITY_FULFILLED: (state, action: PayloadAction<Coverity[]>) => {
      state.coverity.fetching = false;
      state.coverity.data = action.payload;
      state.coverity.selected = 0;
      fetching(state);
    },
    FETCH_BUILD_COVERITY_REJECTED: (state, action: PayloadAction<string>) => {
      state.coverity.fetching = false;
      state.coverity.error = action.payload;
      fetching(state);
    },
    SET_SELECTED_COVERITY_SCAN: (state, action: PayloadAction<string>) => {
      state.coverity.selected = Number(action.payload);
    },
    FETCH_BUILD_PROTEX: state => {
      state.protex.fetching = true;
      state.protex.error = '';
      fetching(state);
    },
    FETCH_BUILD_PROTEX_FULFILLED: (state, action: PayloadAction<Protex[]>) => {
      state.protex.fetching = false;
      state.protex.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_PROTEX_REJECTED: (state, action: PayloadAction<string>) => {
      state.protex.fetching = false;
      state.protex.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_QWIETAI: state => {
      state.qwietAi.fetching = true;
      state.qwietAi.error = '';
      fetching(state);
    },
    FETCH_BUILD_QWIETAI_FULFILLED: (state, action: PayloadAction<QwietAiScan[]>) => {
      state.qwietAi.fetching = false;
      state.qwietAi.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_QWIETAI_REJECTED: (state, action: PayloadAction<string>) => {
      state.qwietAi.fetching = false;
      state.qwietAi.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_VERDIR: state => {
      state.verdir.fetching = true;
      state.verdir.error = '';
      fetching(state);
    },
    FETCH_BUILD_VERDIR_FULFILLED: (state, action: PayloadAction<Verdir>) => {
      state.verdir.fetching = false;
      state.verdir.data = action.payload;
      fetching(state);
    },
    FETCH_BUILD_VERDIR_REJECTED: (state, action: PayloadAction<string>) => {
      state.verdir.fetching = false;
      state.verdir.error = action.payload;
      fetching(state);
    },
    FETCH_BUILD_TESTS: state => {
      state.tests.fetching = true;
      state.tests.error = '';
      fetching(state);
    },
    FETCH_BUILD_TESTS_FULFILLED: (state, action: PayloadAction<TestRecord[]>) => {
      state.tests.fetching = false;
      state.tests.data = addTestSuiteCounts(action.payload);
      state.tests.summary = getTestSummary(action.payload);
      fetching(state);
    },
    FETCH_BUILD_TESTS_REJECTED: (state, action: PayloadAction<string>) => {
      state.tests.fetching = false;
      state.tests.error = action.payload;
      fetching(state);
    },
    SET_SELECTED_TESTS_CHART: (state, action: PayloadAction<TestSummary['Type']>) => {
      state.tests.chart = action.payload;
    },
    SET_SELECTED_TESTS_RECORD: (state, action: PayloadAction<string>) => {
      state.tests.selected = Number(action.payload);
    },
    FETCH_BUILD_INTEROP: state => {
      state.interop.fetching = true;
      state.interop.error = '';
      fetching(state);
    },
    FETCH_BUILD_INTEROP_FULFILLED: (state, action: PayloadAction<InteropRecord[]>) => {
      state.interop.fetching = false;
      state.interop.data = addInteropSuiteCounts(action.payload);
      state.interop.summary = getInteropSummary(action.payload);
      fetching(state);
    },
    FETCH_BUILD_INTEROP_REJECTED: (state, action: PayloadAction<string>) => {
      state.interop.fetching = false;
      state.interop.error = action.payload;
      fetching(state);
    },
    SET_SELECTED_INTEROP_CHART: (state, action: PayloadAction<TestSummary['Type']>) => {
      state.interop.chart = action.payload;
    },
    SET_SELECTED_INTEROP_RECORD: (state, action: PayloadAction<string>) => {
      state.interop.selected = Number(action.payload);
    },
    SET_UPDATE_MILESTONE_VALUE: (state, action: PayloadAction<string>) => {
      state.milestoneForm.BuildMilestone = action.payload;
    },
    SET_UPDATE_MILESTONE_COMMENT: (state, action: PayloadAction<string>) => {
      state.milestoneForm.Comment = action.payload;
    },
    SET_UPDATE_MILESTONE_TAG: (state, action: PayloadAction<boolean>) => {
      state.milestoneForm.TagGithub = action.payload;
    },
    SET_UPDATE_MILESTONE_CUSTOM_TAG: (state, action: PayloadAction<string>) => {
      state.milestoneForm.CustomTag = action.payload;
    },
    UPDATE_MILESTONE: state => {
      state.updatingMilestone = true;
    },
    UPDATE_MILESTONE_FULFILLED: state => {
      state.updatingMilestone = false;
      state.report.data.MileStone = state.milestoneForm.BuildMilestone;
      state.milestoneForm = { ...initialState.milestoneForm };
    },
    UPDATE_MILESTONE_REJECTED: (state, _: PayloadAction<string>) => {
      state.updatingMilestone = false;
    },
    RETAIN: state => {
      state.retainingBuild = true;
    },
    RETAIN_FULFILLED: (state, _: PayloadAction<Action[]>) => {
      state.retainingBuild = false;
      state.record.data.RetainPermanently = 1;
    },
    RETAIN_REJECTED: (state, _: PayloadAction<string | Action[]>) => {
      state.retainingBuild = false;
    },
    RESCHEDULE_AV_SCAN: state => {
      state.reschedulingAvScan = true;
    },
    RESCHEDULE_AV_SCAN_FULFILLED: state => {
      state.reschedulingAvScan = false;
      state.record.data.AVScanStatus = 'Submitted';
      state.record.data.AvScanError = '';
    },
    RESCHEDULE_AV_SCAN_REJECTED: (state, _: PayloadAction<string>) => {
      state.reschedulingAvScan = false;
    },
    RESET_BUILD: () => initialState,
  },
});

export const {
  FETCH_BUILD,
  FETCH_BUILD_FULFILLED,
  FETCH_BUILD_REJECTED,
  FETCH_BUILD_RECORD,
  FETCH_BUILD_RECORD_FULFILLED,
  FETCH_BUILD_RECORD_REJECTED,
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PARAMETERS_FULFILLED,
  FETCH_BUILD_PARAMETERS_REJECTED,
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROMOTIONS_FULFILLED,
  FETCH_BUILD_PROMOTIONS_REJECTED,
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_MILESTONES_FULFILLED,
  FETCH_BUILD_MILESTONES_REJECTED,
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_DEPENDENCIES_FULFILLED,
  FETCH_BUILD_DEPENDENCIES_REJECTED,
  SET_SELECTED_DEPENDENCIES,
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_GRAPH_FULFILLED,
  FETCH_BUILD_GRAPH_REJECTED,
  DECREASE_GRAPH_DEPTH,
  INCREASE_GRAPH_DEPTH,
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERAGE_FULFILLED,
  FETCH_BUILD_COVERAGE_REJECTED,
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_COVERITY_FULFILLED,
  FETCH_BUILD_COVERITY_REJECTED,
  SET_SELECTED_COVERITY_SCAN,
  FETCH_BUILD_PROTEX,
  FETCH_BUILD_PROTEX_FULFILLED,
  FETCH_BUILD_PROTEX_REJECTED,
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_QWIETAI_FULFILLED,
  FETCH_BUILD_QWIETAI_REJECTED,
  FETCH_BUILD_VERDIR,
  FETCH_BUILD_VERDIR_FULFILLED,
  FETCH_BUILD_VERDIR_REJECTED,
  FETCH_BUILD_TESTS,
  FETCH_BUILD_TESTS_FULFILLED,
  FETCH_BUILD_TESTS_REJECTED,
  SET_SELECTED_TESTS_CHART,
  SET_SELECTED_TESTS_RECORD,
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_INTEROP_FULFILLED,
  FETCH_BUILD_INTEROP_REJECTED,
  SET_SELECTED_INTEROP_CHART,
  SET_SELECTED_INTEROP_RECORD,
  SET_UPDATE_MILESTONE_VALUE,
  SET_UPDATE_MILESTONE_COMMENT,
  SET_UPDATE_MILESTONE_TAG,
  SET_UPDATE_MILESTONE_CUSTOM_TAG,
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
  RETAIN,
  RETAIN_FULFILLED,
  RETAIN_REJECTED,
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
  RESET_BUILD,
} = slice.actions;

export default slice.reducer;

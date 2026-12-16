import { beforeEach, describe, expect, it, vi } from 'vitest';
import reducer, {
  initialState,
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
  DECREASE_GRAPH_DEPTH,
  INCREASE_GRAPH_DEPTH,
} from '.';
import {
  mock_artifactory_dependencies,
  mock_build,
  mock_build_record,
  mock_coverage,
  mock_coverity,
  mock_downstream_dependencies,
  mock_ecm_dependencies,
  mock_git_dependencies,
  mock_dependency_graph,
  mock_interop_records,
  mock_interop_summary,
  mock_milestones,
  mock_parameters,
  mock_promotions,
  mock_protex,
  mock_qwiet,
  mock_test_records,
  mock_test_summary,
  mock_upstream_dependencies,
  mock_verdir,
} from '../../../test/mocks/build';
import { Dependencies, TestSummary } from './types';

vi.mock('./helpers', () => ({
  sortPromotions: vi.fn().mockImplementation(values => values),
  sortMilestones: vi.fn().mockImplementation(values => values),
  completeGraph: vi.fn().mockImplementation(() => mock_dependency_graph),
  addTestSuiteCounts: vi.fn().mockImplementation(() => mock_test_records),
  getTestSummary: vi.fn().mockImplementation(() => mock_test_summary),
  addInteropSuiteCounts: vi.fn().mockImplementation(() => mock_interop_records),
  getInteropSummary: vi.fn().mockImplementation(() => mock_interop_summary),
}));

describe('build slice', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_BUILD', () => {
    expect(
      reducer(
        { ...initialState, report: { ...initialState.report, error: 'oops' } },
        FETCH_BUILD({
          product: 'DUMMY',
          component: 'DUMMY',
          version: 'DUMMY',
          branch: 'DUMMY',
          build: 'DUMMY',
        }),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      location: {
        product: 'DUMMY',
        component: 'DUMMY',
        version: 'DUMMY',
        branch: 'DUMMY',
        build: 'DUMMY',
      },
      report: { ...initialState.report, fetching: true },
    });
  });
  it('FETCH_BUILD_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetching: true, report: { ...initialState.report, fetching: true } },
        FETCH_BUILD_FULFILLED(mock_build),
      ),
    ).toEqual({
      ...initialState,
      // this is a special case, fetching flag is left for the other XHR to handle
      fetching: true,
      report: { ...initialState.report, data: mock_build },
    });
  });
  it('FETCH_BUILD_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, fetching: true, report: { ...initialState.report, fetching: true } },
        FETCH_BUILD_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      report: { ...initialState.report, error: 'oops' },
    });
  });

  it('FETCH_BUILD_RECORD', () => {
    expect(
      reducer(
        { ...initialState, record: { ...initialState.record, error: 'oops' } },
        FETCH_BUILD_RECORD(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      record: { ...initialState.record, fetching: true },
    });
  });
  it('FETCH_BUILD_RECORD_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetching: true, record: { ...initialState.record, fetching: true } },
        FETCH_BUILD_RECORD_FULFILLED(mock_build_record),
      ),
    ).toEqual({
      ...initialState,
      record: { ...initialState.record, data: mock_build_record },
    });
  });
  it('FETCH_BUILD_RECORD_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, fetching: true, record: { ...initialState.record, fetching: true } },
        FETCH_BUILD_RECORD_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      record: { ...initialState.record, error: 'oops' },
    });
  });

  it('FETCH_BUILD_PARAMETERS', () => {
    expect(
      reducer(
        { ...initialState, parameters: { ...initialState.parameters, error: 'oops' } },
        FETCH_BUILD_PARAMETERS(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      parameters: { ...initialState.parameters, fetching: true },
    });
  });
  it('FETCH_BUILD_PARAMETERS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          parameters: { ...initialState.parameters, fetching: true },
        },
        FETCH_BUILD_PARAMETERS_FULFILLED(mock_parameters),
      ),
    ).toEqual({
      ...initialState,
      parameters: { ...initialState.parameters, data: mock_parameters },
    });
  });
  it('FETCH_BUILD_PARAMETERS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          parameters: { ...initialState.parameters, fetching: true },
        },
        FETCH_BUILD_PARAMETERS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      parameters: { ...initialState.parameters, error: 'oops' },
    });
  });

  it('FETCH_BUILD_PROMOTIONS', () => {
    expect(
      reducer(
        { ...initialState, promotions: { ...initialState.promotions, error: 'oops' } },
        FETCH_BUILD_PROMOTIONS(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      promotions: { ...initialState.promotions, fetching: true },
    });
  });
  it('FETCH_BUILD_PROMOTIONS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          promotions: { ...initialState.promotions, fetching: true },
        },
        FETCH_BUILD_PROMOTIONS_FULFILLED(mock_promotions),
      ),
    ).toEqual({
      ...initialState,
      promotions: { ...initialState.promotions, data: mock_promotions },
    });
  });
  it('FETCH_BUILD_PROMOTIONS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          promotions: { ...initialState.promotions, fetching: true },
        },
        FETCH_BUILD_PROMOTIONS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      promotions: { ...initialState.promotions, error: 'oops' },
    });
  });

  it('FETCH_BUILD_MILESTONES', () => {
    expect(
      reducer(
        { ...initialState, milestones: { ...initialState.milestones, error: 'oops' } },
        FETCH_BUILD_MILESTONES(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      milestones: { ...initialState.milestones, fetching: true },
    });
  });
  it('FETCH_BUILD_MILESTONES_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          milestones: { ...initialState.milestones, fetching: true },
        },
        FETCH_BUILD_MILESTONES_FULFILLED(mock_milestones),
      ),
    ).toEqual({
      ...initialState,
      milestones: { ...initialState.milestones, data: mock_milestones },
    });
  });
  it('FETCH_BUILD_MILESTONES_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          milestones: { ...initialState.milestones, fetching: true },
        },
        FETCH_BUILD_MILESTONES_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      milestones: { ...initialState.milestones, error: 'oops' },
    });
  });

  it('FETCH_BUILD_DEPENDENCIES', () => {
    expect(
      reducer(
        { ...initialState, dependencies: { ...initialState.dependencies, error: 'oops' } },
        FETCH_BUILD_DEPENDENCIES(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      dependencies: { ...initialState.dependencies, fetching: true },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_FULFILLED UpstreamOrbitDependencies', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_FULFILLED(mock_upstream_dependencies),
      ),
    ).toEqual({
      ...initialState,
      dependencies: {
        ...initialState.dependencies,
        data: mock_upstream_dependencies,
        selected: 'UpstreamOrbitDependencies',
      },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_FULFILLED OrbitDependencies', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_FULFILLED(mock_downstream_dependencies),
      ),
    ).toEqual({
      ...initialState,
      dependencies: {
        ...initialState.dependencies,
        data: mock_downstream_dependencies,
        selected: 'OrbitDependencies',
      },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_FULFILLED ArtifactoryDependencies', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_FULFILLED(mock_artifactory_dependencies),
      ),
    ).toEqual({
      ...initialState,
      dependencies: {
        ...initialState.dependencies,
        data: mock_artifactory_dependencies,
        selected: 'ArtifactoryDependencies',
      },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_FULFILLED EcmDependencies', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_FULFILLED(mock_ecm_dependencies),
      ),
    ).toEqual({
      ...initialState,
      dependencies: {
        ...initialState.dependencies,
        data: mock_ecm_dependencies,
        selected: 'EcmDependencies',
      },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_FULFILLED GitCheckouts', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_FULFILLED(mock_git_dependencies),
      ),
    ).toEqual({
      ...initialState,
      dependencies: {
        ...initialState.dependencies,
        data: mock_git_dependencies,
        selected: 'GitCheckouts',
      },
    });
  });
  it('FETCH_BUILD_DEPENDENCIES_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          dependencies: { ...initialState.dependencies, fetching: true },
        },
        FETCH_BUILD_DEPENDENCIES_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      dependencies: { ...initialState.dependencies, error: 'oops' },
    });
  });

  it('SET_SELECTED_DEPENDENCIES', () => {
    (
      [
        'ArtifactoryDependencies',
        'EcmDependencies',
        'OrbitDependencies',
        'UpstreamOrbitDependencies',
        'GitCheckouts',
      ] as const
    ).forEach(selected => {
      expect(
        reducer(
          {
            ...initialState,
            dependencies: {
              ...initialState.dependencies,
              selected: null as unknown as keyof Dependencies,
            },
          },
          SET_SELECTED_DEPENDENCIES(selected),
        ),
      ).toEqual({
        ...initialState,
        dependencies: { ...initialState.dependencies, selected },
      });
    });
  });

  it('FETCH_BUILD_GRAPH', () => {
    expect(
      reducer(
        { ...initialState, graph: { ...initialState.graph, error: 'oops' } },
        FETCH_BUILD_GRAPH(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      graph: { ...initialState.graph, fetching: true },
    });
  });
  it('FETCH_BUILD_GRAPH_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          graph: { ...initialState.graph, fetching: true },
        },
        FETCH_BUILD_GRAPH_FULFILLED(mock_dependency_graph),
      ),
    ).toEqual({
      ...initialState,
      graph: {
        ...initialState.graph,
        ready: true,
        data: mock_dependency_graph,
      },
    });
  });
  it('FETCH_BUILD_GRAPH_FULFILLED should decrease depth', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          graph: { ...initialState.graph, fetching: true, depth: 5 },
        },
        FETCH_BUILD_GRAPH_FULFILLED(mock_dependency_graph),
      ),
    ).toEqual({
      ...initialState,
      graph: {
        ...initialState.graph,
        ready: true,
        data: mock_dependency_graph,
        depth: 2,
      },
    });
  });
  it('FETCH_BUILD_GRAPH_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          graph: { ...initialState.graph, fetching: true },
        },
        FETCH_BUILD_GRAPH_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      graph: { ...initialState.graph, error: 'oops' },
    });
  });
  it('DECREASE_GRAPH_DEPTH', () => {
    expect(
      reducer(
        {
          ...initialState,
          graph: { ...initialState.graph, depth: 2 },
        },
        DECREASE_GRAPH_DEPTH(),
      ),
    ).toEqual({
      ...initialState,
      graph: { ...initialState.graph, depth: 1 },
    });
  });
  it('DECREASE_GRAPH_DEPTH should not go to zero', () => {
    const state = {
      ...initialState,
      graph: { ...initialState.graph, depth: 1 },
    };
    expect(reducer(state, DECREASE_GRAPH_DEPTH())).toEqual(state);
  });
  it('INCREASE_GRAPH_DEPTH', () => {
    expect(
      reducer(
        {
          ...initialState,
          graph: { ...initialState.graph, depth: 1 },
        },
        INCREASE_GRAPH_DEPTH(),
      ),
    ).toEqual({
      ...initialState,
      graph: { ...initialState.graph, depth: 2 },
    });
  });

  it('FETCH_BUILD_COVERAGE', () => {
    expect(
      reducer(
        { ...initialState, coverage: { ...initialState.coverage, error: 'oops' } },
        FETCH_BUILD_COVERAGE(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      coverage: { ...initialState.coverage, fetching: true },
    });
  });
  it('FETCH_BUILD_COVERAGE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          coverage: { ...initialState.coverage, fetching: true },
        },
        FETCH_BUILD_COVERAGE_FULFILLED(mock_coverage),
      ),
    ).toEqual({
      ...initialState,
      coverage: { ...initialState.coverage, data: mock_coverage },
    });
  });
  it('FETCH_BUILD_COVERAGE_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          coverage: { ...initialState.coverage, fetching: true },
        },
        FETCH_BUILD_COVERAGE_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      coverage: { ...initialState.coverage, error: 'oops' },
    });
  });

  it('FETCH_BUILD_COVERITY', () => {
    expect(
      reducer(
        { ...initialState, coverity: { ...initialState.coverity, error: 'oops', selected: 1 } },
        FETCH_BUILD_COVERITY(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      coverity: { ...initialState.coverity, fetching: true },
    });
  });
  it('FETCH_BUILD_COVERITY_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          coverity: { ...initialState.coverity, fetching: true, selected: 1 },
        },
        FETCH_BUILD_COVERITY_FULFILLED(mock_coverity),
      ),
    ).toEqual({
      ...initialState,
      coverity: { ...initialState.coverity, data: mock_coverity },
    });
  });
  it('FETCH_BUILD_COVERITY_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          coverity: { ...initialState.coverity, fetching: true },
        },
        FETCH_BUILD_COVERITY_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      coverity: { ...initialState.coverity, error: 'oops' },
    });
  });
  it('SET_SELECTED_COVERITY_SCAN', () => {
    expect(reducer(initialState, SET_SELECTED_COVERITY_SCAN('123'))).toEqual({
      ...initialState,
      coverity: { ...initialState.coverity, selected: 123 },
    });
  });

  it('FETCH_BUILD_PROTEX', () => {
    expect(
      reducer(
        { ...initialState, protex: { ...initialState.protex, error: 'oops' } },
        FETCH_BUILD_PROTEX(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      protex: { ...initialState.protex, fetching: true },
    });
  });
  it('FETCH_BUILD_PROTEX_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          protex: { ...initialState.protex, fetching: true },
        },
        FETCH_BUILD_PROTEX_FULFILLED(mock_protex),
      ),
    ).toEqual({
      ...initialState,
      protex: { ...initialState.protex, data: mock_protex },
    });
  });
  it('FETCH_BUILD_PROTEX_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          protex: { ...initialState.protex, fetching: true },
        },
        FETCH_BUILD_PROTEX_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      protex: { ...initialState.protex, error: 'oops' },
    });
  });

  it('FETCH_BUILD_VERDIR', () => {
    expect(
      reducer(
        { ...initialState, verdir: { ...initialState.verdir, error: 'oops' } },
        FETCH_BUILD_VERDIR(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      verdir: { ...initialState.verdir, fetching: true },
    });
  });
  it('FETCH_BUILD_VERDIR_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          verdir: { ...initialState.verdir, fetching: true },
        },
        FETCH_BUILD_VERDIR_FULFILLED(mock_verdir[0]),
      ),
    ).toEqual({
      ...initialState,
      verdir: { ...initialState.verdir, data: mock_verdir[0] },
    });
  });
  it('FETCH_BUILD_VERDIR_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          verdir: { ...initialState.verdir, fetching: true },
        },
        FETCH_BUILD_VERDIR_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      verdir: { ...initialState.verdir, error: 'oops' },
    });
  });

  it('FETCH_BUILD_TESTS', () => {
    expect(
      reducer(
        { ...initialState, tests: { ...initialState.tests, error: 'oops' } },
        FETCH_BUILD_TESTS(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      tests: { ...initialState.tests, fetching: true },
    });
  });
  it('FETCH_BUILD_TESTS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          tests: { ...initialState.tests, fetching: true },
        },
        FETCH_BUILD_TESTS_FULFILLED(mock_test_records),
      ),
    ).toEqual({
      ...initialState,
      tests: { ...initialState.tests, data: mock_test_records, summary: mock_test_summary },
    });
  });
  it('FETCH_BUILD_TESTS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          tests: { ...initialState.tests, fetching: true },
        },
        FETCH_BUILD_TESTS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      tests: { ...initialState.tests, error: 'oops' },
    });
  });
  it('SET_SELECTED_TESTS_CHART', () => {
    (['records', 'suites', 'cases'] as const).forEach(chart => {
      expect(
        reducer(
          {
            ...initialState,
            tests: { ...initialState.tests, chart: null as unknown as TestSummary['Type'] },
          },
          SET_SELECTED_TESTS_CHART(chart),
        ),
      ).toEqual({
        ...initialState,
        tests: { ...initialState.tests, chart },
      });
    });
  });
  it('SET_SELECTED_TESTS_RECORD', () => {
    expect(reducer(initialState, SET_SELECTED_TESTS_RECORD('123'))).toEqual({
      ...initialState,
      tests: { ...initialState.tests, selected: 123 },
    });
  });

  it('FETCH_BUILD_INTEROP', () => {
    expect(
      reducer(
        { ...initialState, interop: { ...initialState.interop, error: 'oops' } },
        FETCH_BUILD_INTEROP(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
      interop: { ...initialState.interop, fetching: true },
    });
  });
  it('FETCH_BUILD_INTEROP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          interop: { ...initialState.interop, fetching: true },
        },
        FETCH_BUILD_INTEROP_FULFILLED(mock_interop_records),
      ),
    ).toEqual({
      ...initialState,
      interop: {
        ...initialState.interop,
        data: mock_interop_records,
        summary: mock_interop_summary,
      },
    });
  });
  it('FETCH_BUILD_INTEROP_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetching: true,
          interop: { ...initialState.interop, fetching: true },
        },
        FETCH_BUILD_INTEROP_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      interop: { ...initialState.interop, error: 'oops' },
    });
  });
  it('SET_SELECTED_INTEROP_CHART', () => {
    (['records', 'suites', 'cases'] as const).forEach(chart => {
      expect(
        reducer(
          {
            ...initialState,
            interop: { ...initialState.interop, chart: null as unknown as TestSummary['Type'] },
          },
          SET_SELECTED_INTEROP_CHART(chart),
        ),
      ).toEqual({
        ...initialState,
        interop: { ...initialState.interop, chart },
      });
    });
  });
  it('SET_SELECTED_INTEROP_RECORD', () => {
    expect(reducer(initialState, SET_SELECTED_INTEROP_RECORD('123'))).toEqual({
      ...initialState,
      interop: { ...initialState.interop, selected: 123 },
    });
  });

  it('SET_UPDATE_MILESTONE_VALUE', () => {
    expect(reducer(initialState, SET_UPDATE_MILESTONE_VALUE('DUMMY'))).toEqual({
      ...initialState,
      milestoneForm: { ...initialState.milestoneForm, BuildMilestone: 'DUMMY' },
    });
  });
  it('SET_UPDATE_MILESTONE_COMMENT', () => {
    expect(reducer(initialState, SET_UPDATE_MILESTONE_COMMENT('DUMMY'))).toEqual({
      ...initialState,
      milestoneForm: { ...initialState.milestoneForm, Comment: 'DUMMY' },
    });
  });
  it('SET_UPDATE_MILESTONE_TAG', () => {
    expect(reducer(initialState, SET_UPDATE_MILESTONE_TAG(true))).toEqual({
      ...initialState,
      milestoneForm: { ...initialState.milestoneForm, TagGithub: true },
    });
  });

  it('UPDATE_MILESTONE', () => {
    expect(reducer(initialState, UPDATE_MILESTONE())).toEqual({
      ...initialState,
      updatingMilestone: true,
    });
  });
  it('UPDATE_MILESTONE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          updatingMilestone: true,
          milestoneForm: {
            ...initialState.milestoneForm,
            BuildMilestone: 'DUMMY',
          },
        },
        UPDATE_MILESTONE_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      report: {
        ...initialState.report,
        data: {
          ...initialState.report.data,
          MileStone: 'DUMMY',
        },
      },
    });
  });
  it('UPDATE_MILESTONE_REJECTED', () => {
    expect(
      reducer({ ...initialState, updatingMilestone: true }, UPDATE_MILESTONE_REJECTED('oops')),
    ).toEqual(initialState);
  });

  it('RETAIN', () => {
    expect(reducer(initialState, RETAIN())).toEqual({
      ...initialState,
      retainingBuild: true,
    });
  });
  it('RETAIN_FULFILLED', () => {
    expect(reducer({ ...initialState, retainingBuild: true }, RETAIN_FULFILLED([]))).toEqual({
      ...initialState,
      record: {
        ...initialState.record,
        data: {
          ...initialState.record.data,
          RetainPermanently: 1,
        },
      },
    });
  });
  it('RETAIN_REJECTED', () => {
    expect(reducer({ ...initialState, retainingBuild: true }, RETAIN_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('RESCHEDULE_AV_SCAN', () => {
    expect(reducer(initialState, RESCHEDULE_AV_SCAN())).toEqual({
      ...initialState,
      reschedulingAvScan: true,
    });
  });
  it('RESCHEDULE_AV_SCAN_FULFILLED', () => {
    expect(
      reducer({ ...initialState, reschedulingAvScan: true }, RESCHEDULE_AV_SCAN_FULFILLED()),
    ).toEqual({
      ...initialState,
      record: {
        ...initialState.record,
        data: {
          ...initialState.record.data,
          AVScanStatus: 'Submitted',
          AvScanError: '',
        },
      },
    });
  });
  it('RESCHEDULE_AV_SCAN_REJECTED', () => {
    expect(
      reducer({ ...initialState, reschedulingAvScan: true }, RESCHEDULE_AV_SCAN_REJECTED('oops')),
    ).toEqual(initialState);
  });

  it('RESET_BUILD', () => {
    expect(
      reducer(
        {
          location: null,
          fetching: true,
          coverage: {
            fetching: true,
            error: 'oops',
            data: mock_coverage,
          },
          coverity: {
            fetching: true,
            error: 'oops',
            data: mock_coverity,
            selected: 1,
          },
          dependencies: {
            fetching: true,
            error: 'oops',
            data: mock_ecm_dependencies,
            selected: 'EcmDependencies',
          },
          graph: {
            fetching: true,
            error: 'oops',
            data: mock_dependency_graph,
            depth: 1,
            ready: false,
          },
          interop: {
            fetching: true,
            error: 'oops',
            data: mock_interop_records,
            chart: 'cases',
            selected: 1,
            summary: mock_interop_summary,
          },
          milestoneForm: {
            BuildMilestone: 'DUMMY',
            Comment: 'DUMMY',
            TagGithub: true,
            CustomTag: '',
          },
          milestones: {
            fetching: true,
            error: 'oops',
            data: mock_milestones,
          },
          parameters: {
            fetching: true,
            error: 'oops',
            data: mock_parameters,
          },
          promotions: {
            fetching: true,
            error: 'oops',
            data: mock_promotions,
          },
          protex: {
            fetching: true,
            error: 'oops',
            data: mock_protex,
          },
          qwietAi: {
            fetching: true,
            error: 'oops',
            data: mock_qwiet,
          },
          record: {
            fetching: true,
            error: 'oops',
            data: mock_build_record,
          },
          report: {
            fetching: true,
            error: 'oops',
            data: mock_build,
          },
          retainingBuild: true,
          reschedulingAvScan: true,
          tests: {
            fetching: true,
            error: 'oops',
            data: mock_test_records,
            chart: 'cases',
            selected: 1,
            summary: mock_test_summary,
          },
          updatingMilestone: true,
          verdir: {
            fetching: true,
            error: 'oops',
            data: mock_verdir[0],
          },
        },
        RESET_BUILD(),
      ),
    ).toEqual(initialState);
  });
});

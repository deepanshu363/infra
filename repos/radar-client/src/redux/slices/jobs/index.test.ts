import { describe, expect, it } from 'vitest';
import {
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
  FETCH_JOBS,
  FETCH_JOBS_FULFILLED,
  FETCH_JOBS_REJECTED,
  SET_JOB_NAME,
  SET_JOB_SCM,
  SET_JOB_REPO_OWNER,
  SET_JOB_REPO_NAME,
  SET_JOB_TYPE,
  SET_JOB_PR_ORIGIN_HEAD,
  SET_JOB_PR_ORIGIN_MERGE,
  SET_JOB_PR_FORK_HEAD,
  SET_JOB_PR_FORK_MERGE,
  SET_JOB_FORK_TRUST,
  SET_JOB_SCM_SCRIPT_PATH,
  SET_JOB_SCM_DISCOVERY,
  SET_JOB_SCM_INCLUDES,
  SET_JOB_SCM_EXCLUDES,
  SET_JOB_SCM_NO_TRIGGER_BRANCH,
  SET_JOB_SCM_BRANCH_BUILD_STRATEGY,
  SET_JOB_GITHUB_INSTANCE,
  SET_JOB_ACTIVE,
  CREATE_JOB,
  CREATE_JOB_FULFILLED,
  CREATE_JOB_REJECTED,
  UPDATE_JOB,
  UPDATE_JOB_FULFILLED,
  UPDATE_JOB_REJECTED,
  DELETE_JOB,
  DELETE_JOB_FULFILLED,
  DELETE_JOB_REJECTED,
  FETCH_GITHUB_INSTANCES,
  FETCH_GITHUB_INSTANCES_FULFILLED,
  FETCH_GITHUB_INSTANCES_REJECTED,
  initialState,
} from '.';
import reducer from '.';
import { StringParameter } from './types';
import { HIDE_MODAL } from '../modals';
import { mocks } from '../launchpad/mocks';
import { SET_TRIGGER_TARGET_COMPONENT } from '../triggers';

export const dummyParameter: StringParameter = {
  choices: null,
  default: 'foo',
  description: 'dummy parameter',
  name: 'DUMMY',
  type: 'StringParameterDefinition',
};
export const otherParameter: StringParameter = {
  ...dummyParameter,
  name: 'ZZZ',
};

describe('Redux jobs reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_JOBS_BY_PRODUCT', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, error: 'OOPS' } },
        FETCH_JOBS_BY_PRODUCT(123),
      ),
    ).toEqual({
      ...initialState,
      productId: 123,
      jobs: { ...initialState.jobs, fetching: true },
    });
  });

  it('should handle FETCH_JOBS_BY_PRODUCT_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, fetching: true } },
        FETCH_JOBS_BY_PRODUCT_FULFILLED([mocks.job]),
      ),
    ).toEqual({ ...initialState, jobs: { ...initialState.jobs, data: [mocks.job] } });
  });

  it('should handle FETCH_JOBS_BY_PRODUCT_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, fetching: true } },
        FETCH_JOBS_BY_PRODUCT_REJECTED('OOPS'),
      ),
    ).toEqual({ ...initialState, jobs: { ...initialState.jobs, error: 'OOPS' } });
  });

  it('should handle FETCH_JOBS_BY_CONFIG', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, error: 'OOPS' } },
        FETCH_JOBS_BY_CONFIG(123),
      ),
    ).toEqual({
      ...initialState,
      jobs: { ...initialState.jobs, fetching: true },
    });
  });

  it('should handle FETCH_JOBS_BY_CONFIG_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, fetching: true } },
        FETCH_JOBS_BY_CONFIG_FULFILLED([mocks.job]),
      ),
    ).toEqual({ ...initialState, jobs: { ...initialState.jobs, data: [mocks.job] } });
  });

  it('should handle FETCH_JOBS_BY_CONFIG_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, jobs: { ...initialState.jobs, fetching: true } },
        FETCH_JOBS_BY_CONFIG_REJECTED('OOPS'),
      ),
    ).toEqual({ ...initialState, jobs: { ...initialState.jobs, error: 'OOPS' } });
  });

  it('should handle FETCH_BRANCHES', () => {
    expect(
      reducer(
        { ...initialState, branches: { ...initialState.branches, error: 'OOPS' } },
        FETCH_BRANCHES('FROM_WEBHOOK'),
      ),
    ).toEqual({
      ...initialState,
      branches: { ...initialState.branches, fetching: true },
    });
  });

  it('should handle FETCH_BRANCHES_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, branches: { ...initialState.branches, fetching: true } },
        FETCH_BRANCHES_FULFILLED(['a', 'b', 'c']),
      ),
    ).toEqual({ ...initialState, branches: { ...initialState.branches, data: ['a', 'b', 'c'] } });
  });

  it('should handle FETCH_BRANCHES_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, branches: { ...initialState.branches, fetching: true } },
        FETCH_BRANCHES_REJECTED('OOPS'),
      ),
    ).toEqual({ ...initialState, branches: { ...initialState.branches, error: 'OOPS' } });
  });

  it('should handle FETCH_PARAMETERS', () => {
    expect(
      reducer(
        { ...initialState, parameters: { ...initialState.parameters, fetching: true } },
        FETCH_PARAMETERS('FROM_WEBHOOK'),
      ),
    ).toEqual({ ...initialState, parameters: { ...initialState.parameters, fetching: true } });
  });

  it('should handle FETCH_PARAMETERS_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, parameters: { ...initialState.parameters, fetching: true } },
        FETCH_PARAMETERS_FULFILLED([otherParameter, dummyParameter]),
      ),
    ).toEqual({
      ...initialState,
      parameters: { ...initialState.parameters, data: [dummyParameter, otherParameter] },
    });
  });

  it('should handle FETCH_PARAMETERS_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, parameters: { ...initialState.parameters, fetching: true } },
        FETCH_PARAMETERS_REJECTED('OOPS'),
      ),
    ).toEqual({ ...initialState, parameters: { ...initialState.parameters, error: 'OOPS' } });
  });

  it('should handle HIDE_MODAL', () => {
    expect(
      reducer(
        {
          ...initialState,
          branches: { ...initialState.branches, data: ['master'] },
          parameters: { ...initialState.parameters, data: [dummyParameter] },
        },
        HIDE_MODAL(),
      ),
    ).toEqual(initialState);
  });

  it('should handle SET_TRIGGER_TARGET_COMPONENT', () => {
    expect(
      reducer(
        {
          ...initialState,
          parameters: { ...initialState.parameters, error: 'OOPS', data: [dummyParameter] },
        },
        SET_TRIGGER_TARGET_COMPONENT('DUMMY'),
      ),
    ).toEqual(initialState);
  });

  it('FETCH_JOBS', () => {
    expect(
      reducer(
        {
          ...initialState,
          jobs: {
            ...initialState.jobs,
            error: 'ERROR',
          },
        },
        FETCH_JOBS({
          product: 'DUMMY1',
          component: 'DUMMY2',
        }),
      ),
    ).toEqual({
      ...initialState,
      jobs: {
        ...initialState.jobs,
        fetching: true,
      },
    });
  });

  it('FETCH_JOBS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          jobs: {
            ...initialState.jobs,
            fetching: true,
          },
        },
        FETCH_JOBS_FULFILLED([mocks.job]),
      ),
    ).toEqual({
      ...initialState,
      jobs: {
        ...initialState.jobs,
        data: [mocks.job],
      },
    });
  });

  it('FETCH_JOBS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          jobs: {
            ...initialState.jobs,
            fetching: true,
          },
        },
        FETCH_JOBS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      jobs: {
        ...initialState.jobs,
        error: 'oops',
      },
    });
  });

  it('SET_JOB_NAME', () => {
    expect(reducer(initialState, SET_JOB_NAME('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, name: 'DUMMY' },
    });
  });

  it('SET_JOB_GITHUB_INSTANCE', () => {
    expect(reducer(initialState, SET_JOB_GITHUB_INSTANCE('2'))).toEqual({
      ...initialState,
      job: { ...initialState.job, githubInstanceId: 2 },
    });
  });
  it('SET_JOB_SCM to github with type pipeline and any branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: '' },
        },
        SET_JOB_SCM('github'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmProvider: 'github', type: 'mb pipeline', scmIncludes: '*' },
    });
  });

  it('SET_JOB_SCM to github with type pipeline and master branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: 'master' },
        },
        SET_JOB_SCM('github'),
      ),
    ).toEqual({
      ...initialState,
      job: {
        ...initialState.job,
        scmProvider: 'github',
        type: 'mb pipeline',
        scmIncludes: 'master',
      },
    });
  });

  it('SET_JOB_SCM to git with type pipeline and any branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: '*' },
        },
        SET_JOB_SCM('git'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmProvider: 'git', type: 'pipeline', scmIncludes: '' },
    });
  });

  it('SET_JOB_SCM to git with type pipeline and master branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: 'master' },
        },
        SET_JOB_SCM('git'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmProvider: 'git', type: 'pipeline', scmIncludes: 'master' },
    });
  });

  it('SET_JOB_SCM to git with type mb pipeline and any branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, scmIncludes: '' },
        },
        SET_JOB_SCM('git'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmProvider: 'git', scmIncludes: '*' },
    });
  });

  it('SET_JOB_SCM to git with type mb pipeline and master branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, scmIncludes: 'master' },
        },
        SET_JOB_SCM('git'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmProvider: 'git', scmIncludes: 'master' },
    });
  });

  it('SET_JOB_REPO_OWNER', () => {
    expect(reducer(initialState, SET_JOB_REPO_OWNER('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, repoOwner: 'DUMMY' },
    });
  });

  it('SET_JOB_REPO_NAME', () => {
    expect(reducer(initialState, SET_JOB_REPO_NAME('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, repoName: 'DUMMY' },
    });
  });

  it('SET_JOB_TYPE to pipeline and any branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'mb pipeline', scmIncludes: '*' },
        },
        SET_JOB_TYPE('pipeline'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, type: 'pipeline', scmIncludes: '' },
    });
  });

  it('SET_JOB_TYPE to pipeline and master branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'mb pipeline', scmIncludes: 'master' },
        },
        SET_JOB_TYPE('pipeline'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, type: 'pipeline', scmIncludes: 'master' },
    });
  });

  it('SET_JOB_TYPE to mb pipeline and any branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: '' },
        },
        SET_JOB_TYPE('mb pipeline'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmIncludes: '*' },
    });
  });

  it('SET_JOB_TYPE to mb pipeline and master branch', () => {
    expect(
      reducer(
        {
          ...initialState,
          job: { ...initialState.job, type: 'pipeline', scmIncludes: 'master' },
        },
        SET_JOB_TYPE('mb pipeline'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, scmIncludes: 'master' },
    });
  });

  it('SET_JOB_PR_ORIGIN_HEAD', () => {
    expect(reducer(initialState, SET_JOB_PR_ORIGIN_HEAD(true))).toEqual({
      ...initialState,
      job: { ...initialState.job, buildOriginPRHead: true },
    });
  });

  it('SET_JOB_PR_ORIGIN_MERGE', () => {
    expect(reducer(initialState, SET_JOB_PR_ORIGIN_MERGE(true))).toEqual({
      ...initialState,
      job: { ...initialState.job, buildOriginPRMerge: true },
    });
  });

  it('SET_JOB_PR_FORK_HEAD', () => {
    expect(reducer(initialState, SET_JOB_PR_FORK_HEAD(true))).toEqual({
      ...initialState,
      job: { ...initialState.job, buildForkPRHead: true },
    });
  });

  it('SET_JOB_PR_FORK_MERGE', () => {
    expect(reducer(initialState, SET_JOB_PR_FORK_MERGE(true))).toEqual({
      ...initialState,
      job: { ...initialState.job, buildForkPRMerge: true },
    });
  });

  it('SET_JOB_FORK_TRUST', () => {
    expect(reducer(initialState, SET_JOB_FORK_TRUST('Nobody'))).toEqual({
      ...initialState,
      job: { ...initialState.job, buildForkTrust: 'Nobody' },
    });
  });

  it('SET_JOB_SCM_SCRIPT_PATH', () => {
    expect(reducer(initialState, SET_JOB_SCM_SCRIPT_PATH('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmScriptPath: 'DUMMY' },
    });
  });

  it('SET_JOB_SCM_INCLUDES', () => {
    expect(reducer(initialState, SET_JOB_SCM_INCLUDES('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmIncludes: 'DUMMY' },
    });
  });

  it('SET_JOB_SCM_EXCLUDES', () => {
    expect(reducer(initialState, SET_JOB_SCM_EXCLUDES('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmExcludes: 'DUMMY' },
    });
  });

  it('SET_JOB_SCM_DISCOVERY for branches', () => {
    expect(reducer(initialState, SET_JOB_SCM_DISCOVERY('branches'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmDiscovery: 'branches' },
    });
  });

  it('SET_JOB_SCM_DISCOVERY for tags', () => {
    expect(reducer(initialState, SET_JOB_SCM_DISCOVERY('tags'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmDiscovery: 'tags' },
    });
  });

  it('SET_JOB_SCM_DISCOVERY for both', () => {
    expect(reducer(initialState, SET_JOB_SCM_DISCOVERY('both'))).toEqual({
      ...initialState,
      job: { ...initialState.job, scmDiscovery: 'both' },
    });
  });

  it('SET_JOB_SCM_NO_TRIGGER_BRANCH', () => {
    expect(reducer(initialState, SET_JOB_SCM_NO_TRIGGER_BRANCH('DUMMY'))).toEqual({
      ...initialState,
      job: { ...initialState.job, noScmTriggerBranch: 'DUMMY' },
    });
  });

  it('SET_JOB_SCM_BRANCH_BUILD_STRATEGY', () => {
    expect(
      reducer(
        initialState,
        SET_JOB_SCM_BRANCH_BUILD_STRATEGY('SkipInitialBuildOnFirstBranchIndexing'),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, branchBuildStrategy: 'SkipInitialBuildOnFirstBranchIndexing' },
    });
  });

  it('SET_JOB_ACTIVE', () => {
    expect(reducer(initialState, SET_JOB_ACTIVE(false))).toEqual({
      ...initialState,
      job: { ...initialState.job, active: false },
    });
  });

  it('CREATE_JOB', () => {
    expect(reducer(initialState, CREATE_JOB())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('CREATE_JOB_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        CREATE_JOB_FULFILLED({
          Id: 123,
          Message: 'DUMMY',
        }),
      ),
    ).toEqual({
      ...initialState,
      job: { ...initialState.job, id: '123' },
    });
  });

  it('CREATE_JOB_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_JOB_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('UPDATE_JOB', () => {
    expect(reducer(initialState, UPDATE_JOB())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('UPDATE_JOB_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_JOB_FULFILLED())).toEqual({
      ...initialState,
    });
  });

  it('UPDATE_JOB_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_JOB_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('DELETE_JOB', () => {
    expect(reducer(initialState, DELETE_JOB({ Id: 2 }))).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('DELETE_JOB_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          jobs: {
            ...initialState.jobs,
            data: [mocks.job, { ...mocks.job, Id: 3 }],
          },
        },
        DELETE_JOB_FULFILLED({ Id: 3 }),
      ),
    ).toEqual({
      ...initialState,
      jobs: {
        ...initialState.jobs,
        data: [mocks.job],
      },
    });
  });

  it('DELETE_JOB_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, DELETE_JOB_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('FETCH_GITHUB_INSTANCES', () => {
    expect(
      reducer(
        {
          ...initialState,
          githubInstances: {
            ...initialState.githubInstances,
            error: 'oops',
          },
        },
        FETCH_GITHUB_INSTANCES(),
      ),
    ).toEqual({
      ...initialState,
      githubInstances: {
        ...initialState.githubInstances,
        fetching: true,
      },
    });
  });

  it('FETCH_GITHUB_INSTANCES_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          githubInstances: {
            ...initialState.githubInstances,
            fetching: true,
          },
        },
        FETCH_GITHUB_INSTANCES_FULFILLED([mocks.githubInstance]),
      ),
    ).toEqual({
      ...initialState,
      githubInstances: {
        ...initialState.githubInstances,
        data: [mocks.githubInstance],
      },
    });
  });

  it('FETCH_GITHUB_INSTANCES_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          githubInstances: {
            ...initialState.githubInstances,
            fetching: true,
          },
        },
        FETCH_GITHUB_INSTANCES_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      githubInstances: {
        ...initialState.githubInstances,
        error: 'oops',
      },
    });
  });
});

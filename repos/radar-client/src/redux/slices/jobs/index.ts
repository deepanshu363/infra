import {
  CreateJobResponse,
  DeleteJobRequest,
  FetchJobsRequest,
  GithubInstance,
  Job,
  JobDiscovery,
  JobForkTrust,
  JobScm,
  JobType,
} from '../jobs/types';
import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { getDefaultGithubInstanceId, mapJobToForm } from '../jobs/helpers';
import { HIDE_MODAL, SHOW_EDIT_JOB_MODAL } from '../modals';
import { JobDataRequest, JobsState, Parameter } from './types';
import { SET_TRIGGER_TARGET_COMPONENT } from '../triggers';

export const initialState: JobsState = {
  productId: 0,
  managing: false,
  branches: {
    data: [],
    error: '',
    fetching: false,
  },
  parameters: {
    data: [],
    error: '',
    fetching: false,
  },
  jobs: {
    data: [],
    error: '',
    fetching: false,
  },
  githubInstances: {
    data: [],
    error: '',
    fetching: false,
  },
  job: mapJobToForm(0),
  branchBuildStrategies: {
    git: ['Default', 'SkipInitialBuildOnFirstBranchIndexing'],
    github: [
      'Default',
      'SkipInitialBuildOnFirstBranchIndexing',
      'SkipInitialBuildWhenGithubChecksAreSuccessful',
    ],
  },
};

export const slice = createSlice({
  name: 'jobs',
  initialState,
  reducers: {
    FETCH_JOBS: (state, _: PayloadAction<FetchJobsRequest>) => {
      state.jobs.fetching = true;
      state.jobs.error = '';
      state.jobs.data = [];
    },
    FETCH_JOBS_FULFILLED: (state, action: PayloadAction<Job[]>) => {
      state.jobs.fetching = false;
      state.jobs.data = action.payload;
    },
    FETCH_JOBS_REJECTED: (state, action: PayloadAction<string>) => {
      state.jobs.fetching = false;
      state.jobs.error = action.payload;
    },
    FETCH_JOBS_BY_CONFIG: (state, _: PayloadAction<number>) => {
      state.jobs.fetching = true;
      state.jobs.error = '';
      state.jobs.data = [];
    },
    FETCH_JOBS_BY_CONFIG_FULFILLED: (state, action: PayloadAction<Job[]>) => {
      state.jobs.fetching = false;
      state.jobs.data = action.payload;
    },
    FETCH_JOBS_BY_CONFIG_REJECTED: (state, action: PayloadAction<string>) => {
      state.jobs.fetching = false;
      state.jobs.error = action.payload;
    },
    FETCH_JOBS_BY_PRODUCT: (state, action: PayloadAction<number>) => {
      state.jobs.fetching = true;
      state.jobs.error = '';
      if (action.payload !== state.productId) {
        state.jobs.data = [];
        state.productId = action.payload;
      }
    },
    FETCH_JOBS_BY_PRODUCT_FULFILLED: (state, action: PayloadAction<Job[]>) => {
      state.jobs.fetching = false;
      state.jobs.data = action.payload;
    },
    FETCH_JOBS_BY_PRODUCT_REJECTED: (state, action: PayloadAction<string>) => {
      state.jobs.fetching = false;
      state.jobs.error = action.payload;
    },
    FETCH_BRANCHES: (state, _: PayloadAction<JobDataRequest>) => {
      state.branches.fetching = true;
      state.branches.error = '';
    },
    FETCH_BRANCHES_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.branches.fetching = false;
      state.branches.data = action.payload.sort();
    },
    FETCH_BRANCHES_REJECTED: (state, action: PayloadAction<string>) => {
      state.branches.fetching = false;
      state.branches.error = action.payload;
    },
    FETCH_PARAMETERS: (state, _: PayloadAction<JobDataRequest>) => {
      state.parameters.fetching = true;
      state.parameters.error = '';
    },
    FETCH_PARAMETERS_FULFILLED: (state, action: PayloadAction<Parameter[]>) => {
      state.parameters.fetching = false;
      state.parameters.data = action.payload.sort((a, b) => a.name.localeCompare(b.name));
    },
    FETCH_PARAMETERS_REJECTED: (state, action: PayloadAction<string>) => {
      state.parameters.fetching = false;
      state.parameters.error = action.payload;
    },
    SET_JOB_COMPONENT: (state, action: PayloadAction<string>) => {
      state.job.componentConfigId = Number(action.payload);
    },
    SET_JOB_NAME: (state, action: PayloadAction<string>) => {
      state.job.name = action.payload;
    },
    SET_JOB_SCM: (state, action: PayloadAction<JobScm>) => {
      state.job.scmProvider = action.payload;
      if (action.payload === 'github') {
        state.job.type = 'mb pipeline';
        if (state.job.scmIncludes === '') {
          state.job.scmIncludes = '*';
        }
      } else if (state.job.type === 'pipeline') {
        if (state.job.scmIncludes === '*') {
          state.job.scmIncludes = '';
        }
      } else {
        if (state.job.scmIncludes === '') {
          state.job.scmIncludes = '*';
        }
      }
      if (
        state.branchBuildStrategies[action.payload].indexOf(state.job.branchBuildStrategy) === -1
      ) {
        // reset branch build strategy if not available for this scm provider
        state.job.branchBuildStrategy = 'Default';
      }
    },
    SET_JOB_REPO_OWNER: (state, action: PayloadAction<string>) => {
      state.job.repoOwner = action.payload;
    },
    SET_JOB_REPO_NAME: (state, action: PayloadAction<string>) => {
      state.job.repoName = action.payload;
    },
    SET_JOB_TYPE: (state, action: PayloadAction<JobType>) => {
      state.job.type = action.payload;
      if (action.payload === 'pipeline') {
        if (state.job.scmIncludes === '*') {
          state.job.scmIncludes = '';
        }
      } else {
        if (state.job.scmIncludes === '') {
          state.job.scmIncludes = '*';
        }
      }
    },
    SET_JOB_PR_ORIGIN_HEAD: (state, action: PayloadAction<boolean>) => {
      state.job.buildOriginPRHead = action.payload;
    },
    SET_JOB_PR_ORIGIN_MERGE: (state, action: PayloadAction<boolean>) => {
      state.job.buildOriginPRMerge = action.payload;
    },
    SET_JOB_PR_FORK_HEAD: (state, action: PayloadAction<boolean>) => {
      state.job.buildForkPRHead = action.payload;
    },
    SET_JOB_PR_FORK_MERGE: (state, action: PayloadAction<boolean>) => {
      state.job.buildForkPRMerge = action.payload;
    },
    SET_JOB_FORK_TRUST: (state, action: PayloadAction<JobForkTrust>) => {
      state.job.buildForkTrust = action.payload;
    },
    SET_JOB_SCM_SCRIPT_PATH: (state, action: PayloadAction<string>) => {
      state.job.scmScriptPath = action.payload;
    },
    SET_JOB_SCM_DISCOVERY: (state, action: PayloadAction<JobDiscovery>) => {
      state.job.scmDiscovery = action.payload;
    },
    SET_JOB_SCM_INCLUDES: (state, action: PayloadAction<string>) => {
      state.job.scmIncludes = action.payload;
    },
    SET_JOB_SCM_EXCLUDES: (state, action: PayloadAction<string>) => {
      state.job.scmExcludes = action.payload;
    },
    SET_JOB_SCM_NO_TRIGGER_BRANCH: (state, action: PayloadAction<string>) => {
      state.job.noScmTriggerBranch = action.payload;
    },
    SET_JOB_SCM_BRANCH_BUILD_STRATEGY: (state, action: PayloadAction<string>) => {
      state.job.branchBuildStrategy = action.payload;
    },
    SET_JOB_GITHUB_INSTANCE: (state, action: PayloadAction<string>) => {
      state.job.githubInstanceId = Number(action.payload);
    },
    SET_JOB_ACTIVE: (state, action: PayloadAction<boolean>) => {
      state.job.active = action.payload;
    },
    CREATE_JOB: state => {
      state.managing = true;
    },
    CREATE_JOB_FULFILLED: (state, action: PayloadAction<CreateJobResponse>) => {
      state.managing = false;
      state.job.id = String(action.payload.Id);
    },
    CREATE_JOB_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_JOB: state => {
      state.managing = true;
    },
    UPDATE_JOB_FULFILLED: state => {
      state.managing = false;
    },
    UPDATE_JOB_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_JOB: (state, _: PayloadAction<DeleteJobRequest>) => {
      state.managing = true;
    },
    DELETE_JOB_FULFILLED: (state, action: PayloadAction<DeleteJobRequest>) => {
      state.managing = false;
      state.jobs.data = state.jobs.data.filter(j => j.Id !== action.payload.Id);
      state.job = mapJobToForm(getDefaultGithubInstanceId(state.githubInstances.data));
    },
    DELETE_JOB_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    FETCH_GITHUB_INSTANCES: state => {
      state.githubInstances.fetching = true;
      state.githubInstances.error = '';
    },
    FETCH_GITHUB_INSTANCES_FULFILLED: (state, action: PayloadAction<GithubInstance[]>) => {
      state.githubInstances.fetching = false;
      state.githubInstances.data = action.payload;
    },
    FETCH_GITHUB_INSTANCES_REJECTED: (state, action: PayloadAction<string>) => {
      state.githubInstances.fetching = false;
      state.githubInstances.error = action.payload;
    },
  },
  extraReducers: builder => {
    builder.addCase(SHOW_EDIT_JOB_MODAL, (state, action) => {
      state.job = mapJobToForm(
        getDefaultGithubInstanceId(state.githubInstances.data),
        action.payload,
      );
    });
    /**
     * The lists of branches and parameters are used in modal dialogs.
     * At the time of writing in the webhook url and build now modals.
     * When these dialogs are closed, we need to clear the lists of
     * available parameters, so that when the dialog is opened
     * the next time we don't accidentally display incorrect data.
     */
    builder.addCase(HIDE_MODAL, state => {
      state.branches.data = [];
      state.parameters.data = [];
    });
    /**
     * Reset the list of parameters when the user backtracks
     * the selection in the edit triggers modal.
     */
    builder.addCase(SET_TRIGGER_TARGET_COMPONENT, state => {
      state.parameters.data = [];
      state.parameters.error = '';
    });
  },
});

export const {
  FETCH_JOBS,
  FETCH_JOBS_FULFILLED,
  FETCH_JOBS_REJECTED,
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
  SET_JOB_COMPONENT,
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
} = slice.actions;

export default slice.reducer;

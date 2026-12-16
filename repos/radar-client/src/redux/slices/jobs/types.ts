import { Fetch } from '../../helpers/types';

export type JobsState = {
  productId: number;
  managing: boolean;
  branches: Fetch<string[]>;
  parameters: Fetch<Parameter[]>;
  githubInstances: Fetch<GithubInstance[]>;
  job: JobForm;
  jobs: Fetch<Job[]>;
  branchBuildStrategies: Record<JobScm, string[]>;
};

export type JobDataRequest = 'FROM_WEBHOOK' | 'FROM_BUILD_NOW' | 'FROM_TRIGGER';

export type JobType = 'pipeline' | 'mb pipeline';
export type JobScm = 'git' | 'github';
export type JobForkTrust = 'Permission' | 'Nobody' | 'Contributors' | 'Everyone';
export type JobDiscovery = 'branches' | 'tags' | 'both';

export type Job = {
  Active: boolean;
  BranchBuildStrategy: string;
  BuildForkPRHead: boolean;
  BuildForkPRMerge: boolean;
  BuildForkTrust: JobForkTrust;
  BuildOriginPRHead: boolean;
  BuildOriginPRMerge: boolean;
  ComponentConfigId: number;
  ComponentConfigLongName: string;
  ComponentConfigShortName: string;
  GithubInstance: GithubInstance;
  Id: number;
  Name: string;
  NoScmTriggerBranch: string;
  ProductId: number;
  ProductLongName: string;
  ProductShortName: string;
  RemoteAuthToken: string;
  RepoName: string;
  RepoOwner: string;
  ScmDiscovery: JobDiscovery;
  ScmExcludes: string;
  ScmIncludes: string;
  ScmProvider: JobScm;
  ScmScriptPath: string;
  Type: JobType;
  Url: string;
};

export type GithubInstance = {
  Id: number;
  Name: string;
  Domain: string;
  SshCredentialId: string;
  TokenCredentialId: string;
};

export type JobForm = {
  id: string;
  componentConfigId: number;
  name: string;
  type: JobType;
  scmDiscovery: JobDiscovery;
  scmIncludes: string;
  scmExcludes: string;
  scmProvider: JobScm;
  scmScriptPath: string;
  repoName: string;
  repoOwner: string;
  buildOriginPRHead: boolean;
  buildOriginPRMerge: boolean;
  buildForkPRHead: boolean;
  buildForkPRMerge: boolean;
  buildForkTrust: JobForkTrust;
  remoteAuthToken?: string;
  branchBuildStrategy: string;
  noScmTriggerBranch: string;
  active: boolean;
  githubInstanceId: number;
};

export type FetchJobsRequest = {
  product: string;
  component: string;
};

export type UpdateJobResponse = {
  Message: string;
};

export type CreateJobResponse = UpdateJobResponse & {
  Id: number;
};

export type DeleteJobRequest = {
  Id: number;
};

// This is default type for handling unimplemented parameter `type`s
export type StringParameter = {
  choices: null;
  default: string;
  description: string | null;
  name: string;
  type: 'StringParameterDefinition';
  value?: string;
};

export type ChoiceParameter = {
  choices: string[];
  default: string;
  description: string | null;
  name: string;
  type: 'ChoiceParameterDefinition';
  value?: string;
};

export type BooleanParameter = {
  choices: null;
  default: 'true' | 'false';
  description: string | null;
  name: string;
  type: 'BooleanParameterDefinition';
  value?: string;
};

export type Parameter = StringParameter | ChoiceParameter | BooleanParameter;

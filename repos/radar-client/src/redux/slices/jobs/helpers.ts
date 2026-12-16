import { GithubInstance, Job, JobForm } from './types';

export const mapJobToForm = (defaultGithubInstanceId: number, job?: Job): JobForm => {
  if (!job) {
    return {
      id: '',
      componentConfigId: 0,
      name: '',
      type: 'mb pipeline',
      scmDiscovery: 'branches',
      scmIncludes: '*',
      scmExcludes: '',
      scmProvider: 'github',
      scmScriptPath: '',
      repoName: '',
      repoOwner: '',
      buildOriginPRHead: false,
      buildOriginPRMerge: false,
      buildForkPRHead: false,
      buildForkPRMerge: false,
      buildForkTrust: 'Permission',
      branchBuildStrategy: 'SkipInitialBuildOnFirstBranchIndexing',
      noScmTriggerBranch: '',
      active: true,
      githubInstanceId: defaultGithubInstanceId,
    };
  } else {
    return {
      id: String(job.Id),
      componentConfigId: job.ComponentConfigId,
      name: job.Name,
      type: job.Type,
      scmDiscovery: job.ScmDiscovery,
      scmIncludes: job.ScmIncludes,
      scmExcludes: job.ScmExcludes,
      scmProvider: job.ScmProvider,
      scmScriptPath: job.ScmScriptPath,
      repoName: job.RepoName,
      repoOwner: job.RepoOwner,
      buildOriginPRHead: job.BuildOriginPRHead,
      buildOriginPRMerge: job.BuildOriginPRMerge,
      buildForkPRHead: job.BuildForkPRHead,
      buildForkPRMerge: job.BuildForkPRMerge,
      buildForkTrust: job.BuildForkTrust,
      branchBuildStrategy: job.BranchBuildStrategy,
      noScmTriggerBranch: job.NoScmTriggerBranch || '',
      active: job.Active,
      remoteAuthToken: job.RemoteAuthToken,
      githubInstanceId: job.GithubInstance.Id,
    };
  }
};

export const getDefaultGithubInstanceId = (githubInstances: GithubInstance[]) =>
  githubInstances[0]?.Id ?? 0;

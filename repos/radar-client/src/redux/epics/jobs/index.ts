import { createJobEpic } from './createJobEpic';
import { deleteJobEpic } from './deleteJobEpic';
import { fetchBranchesEpic } from './fetchBranchesEpic';
import { fetchGithubInstancesEpic } from './fetchGithubInstancesEpic';
import { fetchJobsByConfigEpic } from './fetchJobsByConfigEpic';
import { fetchJobsByProductEpic } from './fetchJobsByProductEpic';
import { fetchJobsEpic } from './fetchJobsEpic';
import { fetchParametersEpic } from './fetchParametersEpic';
import { reloadEpics } from './reloadEpics';
import { toastEpics } from './toastEpics';
import { updateJobEpic } from './updateJobEpic';

export const jobsEpics = [
  createJobEpic,
  deleteJobEpic,
  fetchBranchesEpic,
  fetchGithubInstancesEpic,
  fetchJobsByConfigEpic,
  fetchJobsByProductEpic,
  fetchJobsEpic,
  fetchParametersEpic,
  updateJobEpic,
  ...reloadEpics,
  ...toastEpics,
];

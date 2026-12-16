import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import { FETCH_JOBS, FETCH_JOBS_FULFILLED, FETCH_JOBS_REJECTED } from '../../slices/jobs';
import { FetchJobsRequest } from '../../slices/jobs/types';

export const fetchJobsEpic = ajaxGetEpicFactory(
  (payload: FetchJobsRequest) =>
    `BuildSystemJob/getBuildSystemJobs?product=${payload.product}&component=${payload.component}`,
  FETCH_JOBS,
  FETCH_JOBS_FULFILLED,
  FETCH_JOBS_REJECTED,
);

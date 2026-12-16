import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { FETCH_JOBS, FETCH_JOBS_FULFILLED, FETCH_JOBS_REJECTED } from '../../slices/jobs';
import { fetchJobsEpic } from './fetchJobsEpic';

ajaxGetEpicTester(
  { fetchJobsEpic },
  [
    {
      payload: { product: 'DUMMY1', component: 'DUMMY2' },
      url: 'BuildSystemJob/getBuildSystemJobs?product=DUMMY1&component=DUMMY2',
    },
  ],
  FETCH_JOBS,
  FETCH_JOBS_FULFILLED,
  FETCH_JOBS_REJECTED,
);

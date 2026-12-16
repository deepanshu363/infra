import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
} from '../../slices/jobs';
import { fetchJobsByConfigEpic } from './fetchJobsByConfigEpic';

ajaxGetEpicTester(
  { fetchJobsByConfigEpic },
  [{ payload: 123, url: 'BuildSystemJob/getBuildSystemJobsByConfigId?configId=123' }],
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
);

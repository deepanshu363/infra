import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
} from '../../slices/jobs';

export const fetchJobsByConfigEpic = ajaxGetEpicFactory(
  (payload: number) => `BuildSystemJob/getBuildSystemJobsByConfigId?configId=${payload}`,
  FETCH_JOBS_BY_CONFIG,
  FETCH_JOBS_BY_CONFIG_FULFILLED,
  FETCH_JOBS_BY_CONFIG_REJECTED,
);

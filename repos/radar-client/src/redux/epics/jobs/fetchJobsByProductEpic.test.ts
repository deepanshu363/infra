import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
} from '../../slices/jobs';
import { fetchJobsByProductEpic } from './fetchJobsByProductEpic';

ajaxGetEpicTester(
  { fetchJobsByProductEpic },
  [{ payload: 123, url: 'BuildSystemJob/getBuildSystemJobsByProductId?productId=123' }],
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
);

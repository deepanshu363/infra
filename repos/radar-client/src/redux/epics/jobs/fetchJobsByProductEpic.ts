import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
} from '../../slices/jobs';

export const fetchJobsByProductEpic = ajaxGetEpicFactory(
  (payload: number) => `BuildSystemJob/getBuildSystemJobsByProductId?productId=${payload}`,
  FETCH_JOBS_BY_PRODUCT,
  FETCH_JOBS_BY_PRODUCT_FULFILLED,
  FETCH_JOBS_BY_PRODUCT_REJECTED,
);

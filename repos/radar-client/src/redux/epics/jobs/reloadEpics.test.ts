import { createMapWithStateTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  CREATE_JOB_FULFILLED,
  FETCH_JOBS_BY_PRODUCT,
  UPDATE_JOB_FULFILLED,
} from '../../slices/jobs';
import { reloadEpics } from './reloadEpics';

let index = 0;
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createMapWithStateTest({ CREATE_JOB_FULFILLED }, { FETCH_JOBS_BY_PRODUCT }, 123, {
    product: { id: 123 },
  }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createMapWithStateTest({ UPDATE_JOB_FULFILLED }, { FETCH_JOBS_BY_PRODUCT }, 123, {
    product: { id: 123 },
  }),
]);

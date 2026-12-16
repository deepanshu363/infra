import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_TESTS,
  FETCH_BUILD_TESTS_FULFILLED,
  FETCH_BUILD_TESTS_REJECTED,
} from '../../slices/build';

export const fetchTestsEpic = ajaxGetEpicFactory(
  (payload: number) => `Test/TestResults?BuildRecordId=${payload}`,
  FETCH_BUILD_TESTS,
  FETCH_BUILD_TESTS_FULFILLED,
  FETCH_BUILD_TESTS_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);

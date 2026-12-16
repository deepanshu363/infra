import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_TESTS,
  FETCH_BUILD_TESTS_FULFILLED,
  FETCH_BUILD_TESTS_REJECTED,
} from '../../slices/build';
import { fetchTestsEpic } from './fetchTestsEpic';

ajaxGetEpicTester(
  { fetchTestsEpic },
  [
    {
      url: 'Test/TestResults?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_TESTS,
  FETCH_BUILD_TESTS_FULFILLED,
  FETCH_BUILD_TESTS_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

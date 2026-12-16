import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERAGE_FULFILLED,
  FETCH_BUILD_COVERAGE_REJECTED,
} from '../../slices/build';
import { fetchCoverageEpic } from './fetchCoverageEpic';

ajaxGetEpicTester(
  { fetchCoverageEpic },
  [
    {
      url: 'CodeCoverage/CodeCoverageResults?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERAGE_FULFILLED,
  FETCH_BUILD_COVERAGE_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

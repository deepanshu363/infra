import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_COVERITY_FULFILLED,
  FETCH_BUILD_COVERITY_REJECTED,
} from '../../slices/build';
import { fetchCoverityEpic } from './fetchCoverityEpic';

ajaxGetEpicTester(
  { fetchCoverityEpic },
  [
    {
      url: 'Coverity/CoverityResults?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_COVERITY_FULFILLED,
  FETCH_BUILD_COVERITY_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

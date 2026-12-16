import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_RECORD,
  FETCH_BUILD_RECORD_FULFILLED,
  FETCH_BUILD_RECORD_REJECTED,
} from '../../slices/build';
import { fetchRecordEpic } from './fetchRecordEpic';

ajaxGetEpicTester(
  { fetchRecordEpic },
  [
    {
      url: 'Build/BuildRecord?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_RECORD,
  FETCH_BUILD_RECORD_FULFILLED,
  FETCH_BUILD_RECORD_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

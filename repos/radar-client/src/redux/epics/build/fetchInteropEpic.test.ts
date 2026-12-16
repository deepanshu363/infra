import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_INTEROP_FULFILLED,
  FETCH_BUILD_INTEROP_REJECTED,
} from '../../slices/build';
import { fetchInteropEpic } from './fetchInteropEpic';

ajaxGetEpicTester(
  { fetchInteropEpic },
  [
    {
      url: 'InterOp/InterOpTestResults?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_INTEROP_FULFILLED,
  FETCH_BUILD_INTEROP_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

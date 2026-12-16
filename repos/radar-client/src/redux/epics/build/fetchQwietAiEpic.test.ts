import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_QWIETAI_FULFILLED,
  FETCH_BUILD_QWIETAI_REJECTED,
} from '../../slices/build';
import { fetchQwietAiEpic } from './fetchQwietAiEpic';

ajaxGetEpicTester(
  { fetchQwietAiEpic },
  [
    {
      url: 'QwietAi/Scans?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_QWIETAI_FULFILLED,
  FETCH_BUILD_QWIETAI_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

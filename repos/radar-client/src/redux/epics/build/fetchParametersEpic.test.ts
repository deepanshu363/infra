import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PARAMETERS_FULFILLED,
  FETCH_BUILD_PARAMETERS_REJECTED,
} from '../../slices/build';
import { fetchParametersEpic } from './fetchParametersEpic';

ajaxGetEpicTester(
  { fetchParametersEpic },
  [
    {
      url: 'Build/GetParameters?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PARAMETERS_FULFILLED,
  FETCH_BUILD_PARAMETERS_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

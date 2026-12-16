import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
} from '../../slices/signing';
import { updateServiceEpic, UPDATE_SERVICE_API } from './updateServiceEpic';

ajaxPostEpicTester(
  { updateServiceEpic },
  UPDATE_SERVICE_API,
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { service: 123 } },
      mapped: 123,
    },
  ],
);

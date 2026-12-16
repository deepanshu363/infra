import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_TRIGGERS,
  FETCH_TRIGGERS_FULFILLED,
  FETCH_TRIGGERS_REJECTED,
} from '../../slices/triggers';
import { fetchTriggersEpic } from './fetchTriggersEpic';

ajaxGetEpicTester(
  { fetchTriggersEpic },
  [{ payload: 123, url: 'JobTriggerConfig/Triggers?productId=123' }],
  FETCH_TRIGGERS,
  FETCH_TRIGGERS_FULFILLED,
  FETCH_TRIGGERS_REJECTED,
  CANCEL,
  [
    {
      state: { product: { id: 123 } },
      mapped: 123,
    },
  ],
);

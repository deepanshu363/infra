import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import { UPDATE_TYPE, UPDATE_TYPE_FULFILLED, UPDATE_TYPE_REJECTED } from '../../slices/signing';
import { updateTypeEpic, UPDATE_TYPE_API } from './updateTypeEpic';

ajaxPostEpicTester(
  { updateTypeEpic },
  UPDATE_TYPE_API,
  UPDATE_TYPE,
  UPDATE_TYPE_FULFILLED,
  UPDATE_TYPE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { type: 123 } },
      mapped: 123,
    },
  ],
);

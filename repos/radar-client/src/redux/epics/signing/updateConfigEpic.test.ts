import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
} from '../../slices/signing';
import { updateConfigEpic, UPDATE_CONFIG_API } from './updateConfigEpic';

ajaxPostEpicTester(
  { updateConfigEpic },
  UPDATE_CONFIG_API,
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { config: 123 } },
      mapped: 123,
    },
  ],
);

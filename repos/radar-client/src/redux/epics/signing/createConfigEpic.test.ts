import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
} from '../../slices/signing';
import { createConfigEpic, CREATE_CONFIG_API } from './createConfigEpic';

ajaxPostEpicTester(
  { createConfigEpic },
  CREATE_CONFIG_API,
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { config: 123 } },
      mapped: 123,
    },
  ],
);

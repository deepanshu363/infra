import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
} from '../../slices/signing';
import { createServiceEpic, CREATE_SERVICE_API } from './createServiceEpic';

ajaxPostEpicTester(
  { createServiceEpic },
  CREATE_SERVICE_API,
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { service: 123 } },
      mapped: 123,
    },
  ],
);

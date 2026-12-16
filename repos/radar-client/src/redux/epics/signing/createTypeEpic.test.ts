import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import { CREATE_TYPE, CREATE_TYPE_FULFILLED, CREATE_TYPE_REJECTED } from '../../slices/signing';
import { createTypeEpic, CREATE_TYPE_API } from './createTypeEpic';

ajaxPostEpicTester(
  { createTypeEpic },
  CREATE_TYPE_API,
  CREATE_TYPE,
  CREATE_TYPE_FULFILLED,
  CREATE_TYPE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { type: 123 } },
      mapped: 123,
    },
  ],
);

import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';
import { createProductGroupEpic, CREATE_PRODUCT_GROUP_API } from './createProductGroupEpic';

ajaxPostEpicTester(
  { createProductGroupEpic },
  CREATE_PRODUCT_GROUP_API,
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
  CANCEL,
  [
    {
      state: { permissions: { form: 'DUMMY' } },
      mapped: 'DUMMY',
    },
  ],
  [
    {
      response: { Id: '123' },
      mapped: 123,
    },
  ],
);

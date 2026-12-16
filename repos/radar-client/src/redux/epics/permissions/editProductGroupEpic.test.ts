import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';
import { editProductGroupEpic, EDIT_PRODUCT_GROUP_API } from './editProductGroupEpic';

ajaxPostEpicTester(
  { editProductGroupEpic },
  EDIT_PRODUCT_GROUP_API,
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
  CANCEL,
  [
    {
      state: {
        permissions: { form: { id: 123, name: 'DUMMY', permissions: 0, restricted: false } },
      },
      mapped: { groupId: 123, id: 123, name: 'DUMMY', permissions: 0, restricted: false },
    },
  ],
);

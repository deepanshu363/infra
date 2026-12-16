import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
} from '../../slices/permissions';
import {
  removePermissionsFromProductGroupEpic,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_API,
} from './removePermissionsFromProductGroupEpic';

ajaxPostEpicTester(
  { removePermissionsFromProductGroupEpic },
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_API,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: ['DUMMY'],
      state: { permissions: { group: { id: 123 } } },
      mapped: { groupId: 123, permissions: ['DUMMY'] },
    },
  ],
);

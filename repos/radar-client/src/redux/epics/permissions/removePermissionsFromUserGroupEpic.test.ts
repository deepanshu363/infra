import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
} from '../../slices/permissions';
import {
  removePermissionsFromUserGroupEpic,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_API,
} from './removePermissionsFromUserGroupEpic';

ajaxPostEpicTester(
  { removePermissionsFromUserGroupEpic },
  REMOVE_PERMISSIONS_FROM_USER_GROUP_API,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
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

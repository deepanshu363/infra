import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
  ADD_PERMISSIONS_TO_USER_GROUP,
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
} from '../../slices/permissions';
import {
  addPermissionsToUserGroupEpic,
  ADD_PERMISSIONS_TO_USER_GROUP_API,
} from './addPermissionsToUserGroupEpic';

ajaxPostEpicTester(
  { addPermissionsToUserGroupEpic },
  ADD_PERMISSIONS_TO_USER_GROUP_API,
  ADD_PERMISSIONS_TO_USER_GROUP,
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: ['DUMMY'],
      state: { permissions: { group: { id: 123 } } },
      mapped: { groupId: 123, permissions: ['DUMMY'] },
    },
  ],
);

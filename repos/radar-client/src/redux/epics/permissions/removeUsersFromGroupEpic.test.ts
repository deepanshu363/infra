import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  REMOVE_USERS_FROM_GROUP,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
} from '../../slices/permissions';
import { removeUsersFromGroupEpic, REMOVE_USERS_FROM_GROUP_API } from './removeUsersFromGroupEpic';

ajaxPostEpicTester(
  { removeUsersFromGroupEpic },
  REMOVE_USERS_FROM_GROUP_API,
  REMOVE_USERS_FROM_GROUP,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: ['DUMMY'],
      state: { permissions: { group: { id: 123 }, users: [{ id: 456, name: 'DUMMY' }] } },
      mapped: { groupId: 123, userIds: [456] },
    },
  ],
);

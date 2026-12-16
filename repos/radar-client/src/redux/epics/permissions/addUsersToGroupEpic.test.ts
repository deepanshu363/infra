import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  ADD_USERS_TO_GROUP,
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
} from '../../slices/permissions';
import { addUsersToGroupEpic, ADD_USERS_TO_GROUP_API } from './addUsersToGroupEpic';

ajaxPostEpicTester(
  { addUsersToGroupEpic },
  ADD_USERS_TO_GROUP_API,
  ADD_USERS_TO_GROUP,
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: ['DUMMY'],
      state: { permissions: { group: { id: 123 }, users: [{ id: 456, name: 'DUMMY' }] } },
      mapped: { groupId: 123, userIds: [456] },
    },
  ],
);

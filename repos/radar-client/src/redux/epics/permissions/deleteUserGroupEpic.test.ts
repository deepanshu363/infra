import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
} from '../../slices/permissions';
import { deleteUserGroupEpic, DELETE_USER_GROUP_API } from './deleteUserGroupEpic';

ajaxPostEpicTester(
  { deleteUserGroupEpic },
  DELETE_USER_GROUP_API,
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: 123,
      mapped: { groupId: 123 },
    },
  ],
);

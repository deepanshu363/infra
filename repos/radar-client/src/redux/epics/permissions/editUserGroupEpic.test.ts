import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
} from '../../slices/permissions';
import { editUserGroupEpic, EDIT_USER_GROUP_API } from './editUserGroupEpic';

ajaxPostEpicTester(
  { editUserGroupEpic },
  EDIT_USER_GROUP_API,
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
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

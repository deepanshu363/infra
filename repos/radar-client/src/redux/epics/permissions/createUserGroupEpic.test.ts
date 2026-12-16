import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
} from '../../slices/permissions';
import { createUserGroupEpic, CREATE_USER_GROUP_API } from './createUserGroupEpic';

ajaxPostEpicTester(
  { createUserGroupEpic },
  CREATE_USER_GROUP_API,
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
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

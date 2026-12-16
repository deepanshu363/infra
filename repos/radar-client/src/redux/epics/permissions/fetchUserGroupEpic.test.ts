import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
} from '../../slices/permissions';
import { fetchUserGroupEpic } from './fetchUserGroupEpic';

ajaxGetEpicTester(
  { fetchUserGroupEpic },
  [{ payload: 123, url: 'Membership/Group?groupId=123' }],
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
);

import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
} from '../../slices/permissions';

export const fetchUserGroupEpic = ajaxGetEpicFactory(
  (payload: number) => `Membership/Group?groupId=${payload}`,
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
);

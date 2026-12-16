import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
} from '../../slices/user';

export const fetchUserPermissionsEpic = ajaxGetEpicFactory(
  'Membership/LoggedInUserPermissions',
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
);

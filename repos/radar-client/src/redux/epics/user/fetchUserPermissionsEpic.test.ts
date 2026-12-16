import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
} from '../../slices/user';
import { fetchUserPermissionsEpic } from './fetchUserPermissionsEpic';

ajaxGetEpicTester(
  { fetchUserPermissionsEpic },
  'Membership/LoggedInUserPermissions',
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
);

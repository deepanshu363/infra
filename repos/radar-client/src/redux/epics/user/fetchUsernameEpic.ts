import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
} from '../../slices/user';

export const fetchUsernameEpic = ajaxGetEpicFactory(
  'User/GetUsername',
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
);

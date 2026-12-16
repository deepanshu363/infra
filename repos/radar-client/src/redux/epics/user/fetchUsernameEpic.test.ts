import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
} from '../../slices/user';
import { fetchUsernameEpic } from './fetchUsernameEpic';

ajaxGetEpicTester(
  { fetchUsernameEpic },
  'User/GetUsername',
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
);

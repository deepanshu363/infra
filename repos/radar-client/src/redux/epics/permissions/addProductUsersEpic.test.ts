import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
} from '../../slices/permissions';
import { addProductUsersEpic, ADD_PRODUCT_USERS_API } from './addProductUsersEpic';

ajaxPostEpicTester(
  { addProductUsersEpic },
  ADD_PRODUCT_USERS_API,
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
);

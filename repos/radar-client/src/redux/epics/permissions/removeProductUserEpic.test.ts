import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
} from '../../slices/permissions';
import { removeProductUserEpic, REMOVE_PRODUCT_USER_API } from './removeProductUserEpic';

ajaxPostEpicTester(
  { removeProductUserEpic },
  REMOVE_PRODUCT_USER_API,
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
);

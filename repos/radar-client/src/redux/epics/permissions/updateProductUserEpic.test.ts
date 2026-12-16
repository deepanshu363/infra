import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
} from '../../slices/permissions';
import { updateProductUserEpic, UPDATE_PRODUCT_USER_API } from './updateProductUserEpic';

ajaxPostEpicTester(
  { updateProductUserEpic },
  UPDATE_PRODUCT_USER_API,
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
);

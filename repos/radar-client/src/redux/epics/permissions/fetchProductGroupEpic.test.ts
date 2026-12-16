import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';
import { fetchProductGroupEpic } from './fetchProductGroupEpic';

ajaxGetEpicTester(
  { fetchProductGroupEpic },
  [{ payload: 123, url: 'Membership/ProductGroup?groupId=123' }],
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
);

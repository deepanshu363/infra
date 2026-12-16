import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';

export const fetchProductGroupEpic = ajaxGetEpicFactory(
  (payload: number) => `Membership/ProductGroup?groupId=${payload}`,
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
);

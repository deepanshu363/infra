import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
} from '../../slices/permissions';

export const fetchAllPermissionsEpic = ajaxGetEpicFactory(
  (productId: number) => `Membership/All?productId=${productId}`,
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
  CANCEL,
  (_, state) => state.product.id,
);

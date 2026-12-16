import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory, PENDING_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
} from '../../slices/product';

/**
 * This epic is used to resolve a product short name (from the URL)
 * to the corresponding product id (used to make requests to the backend).
 *
 * @see `useProductId()` hook
 */
export const fetchProductEpic = ajaxGetEpicFactory(
  (shortName: string) => `Product/GetProductByShortName?shortName=${shortName}`,
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  response => response.ProductID,
);

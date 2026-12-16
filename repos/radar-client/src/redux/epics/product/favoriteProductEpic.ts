import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';
import {
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
} from '../../slices/product';

export const TOGGLE_FAVORITE_API: Api = {
  action: 'update',
  controller: 'product',
  method: 'favorite',
};

/**
 * This epic is used to toggle the favorite state of the current product.
 */
export const favoriteProductEpic = ajaxPostEpicFactory(
  TOGGLE_FAVORITE_API,
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

import { Api } from '../../helpers/types';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  DISABLE_PRODUCT,
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
} from '../../slices/product';

export const DISABLE_PRODUCT_API: Api = {
  action: 'disable',
  controller: 'product',
  method: 'disable',
};

/**
 * This epic is used to disable the currently selected product.
 */
export const disableProductEpic = ajaxPostEpicFactory(
  DISABLE_PRODUCT_API,
  DISABLE_PRODUCT,
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
);

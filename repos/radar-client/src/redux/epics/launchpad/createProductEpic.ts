import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
} from '../../slices/launchpad';

export const CREATE_PRODUCT_API: Api = {
  action: 'create',
  controller: 'product',
  method: 'create',
};

export const createProductEpic = ajaxPostEpicFactory(
  CREATE_PRODUCT_API,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  CANCEL,
  (_, state) => state.launchpad.product,
  response => response.Id,
);

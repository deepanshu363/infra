import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
} from '../../slices/permissions';

export const UPDATE_PRODUCT_USER_API: Api = {
  action: 'update',
  controller: 'membership',
  method: 'updateproductgroupuser',
};

export const updateProductUserEpic = ajaxPostEpicFactory(
  UPDATE_PRODUCT_USER_API,
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

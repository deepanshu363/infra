import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import {
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
} from '../../slices/permissions';

export const REMOVE_PRODUCT_USER_API: Api = {
  action: 'remove',
  controller: 'membership',
  method: 'removeusersfromproduct',
};

export const removeProductUserEpic = ajaxPostEpicFactory(
  REMOVE_PRODUCT_USER_API,
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

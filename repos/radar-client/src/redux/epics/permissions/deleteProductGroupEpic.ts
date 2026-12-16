import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import {
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';

export const DELETE_PRODUCT_GROUP_API: Api = {
  action: 'delete',
  controller: 'membership',
  method: 'deleteproductgroup',
};

export const deleteProductGroupEpic = ajaxPostEpicFactory(
  DELETE_PRODUCT_GROUP_API,
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
  CANCEL,
  payload => ({ groupId: payload }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

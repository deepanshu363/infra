import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_REJECTED,
} from '../../slices/products';

export const UPDATE_CAN_KEEP_API: Api = {
  action: 'update keep node flag',
  controller: 'product',
  method: 'updatecankeepnodeonfailure',
};

export const updateCanKeepEpic = ajaxPostEpicFactory(
  UPDATE_CAN_KEEP_API,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

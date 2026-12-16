import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory, FULFILLED_PAYLOAD_FROM_REQUEST } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_REJECTED,
} from '../../slices/products';

export const UPDATE_ACTIVE_FLAG_API: Api = {
  action: 'update product active flag',
  controller: 'product',
  method: 'updateactiveflag',
};

export const updateActiveFlagEpic = ajaxPostEpicFactory(
  UPDATE_ACTIVE_FLAG_API,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_REJECTED,
  CANCEL,
  payload => ({ ...payload, Active: Number(payload.Active) }),
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

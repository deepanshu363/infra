import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { DELETE_TYPE, DELETE_TYPE_FULFILLED, DELETE_TYPE_REJECTED } from '../../slices/signing';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';

export const DELETE_TYPE_API: Api = {
  action: 'delete',
  controller: 'signing',
  method: 'deletetype',
};

export const deleteTypeEpic = ajaxPostEpicFactory(
  DELETE_TYPE_API,
  DELETE_TYPE,
  DELETE_TYPE_FULFILLED,
  DELETE_TYPE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

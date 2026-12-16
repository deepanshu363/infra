import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
} from '../../slices/signing';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';

export const DELETE_CONFIG_API: Api = {
  action: 'delete',
  controller: 'signing',
  method: 'deleteconfig',
};

export const deleteConfigEpic = ajaxPostEpicFactory(
  DELETE_CONFIG_API,
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

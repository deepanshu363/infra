import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
} from '../../slices/signing';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';

export const DELETE_SERVICE_API: Api = {
  action: 'delete',
  controller: 'signing',
  method: 'deleteservice',
};

export const deleteServiceEpic = ajaxPostEpicFactory(
  DELETE_SERVICE_API,
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

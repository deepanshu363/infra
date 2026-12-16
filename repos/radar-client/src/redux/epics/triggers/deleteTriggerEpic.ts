import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
} from '../../slices/triggers';

export const DELETE_TRIGGER_API: Api = {
  action: 'delete',
  controller: 'jobtriggerconfig',
  method: 'deletejobtriggerconfig',
};

export const deleteTriggerEpic = ajaxPostEpicFactory(
  DELETE_TRIGGER_API,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

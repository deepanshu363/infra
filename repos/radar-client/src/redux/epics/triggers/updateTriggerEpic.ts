import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { Api } from '../../helpers/types';
import { withAnyVersion } from '../../slices/triggers/helpers';

export const UPDATE_TRIGGER_API: Api = {
  action: 'update',
  controller: 'jobtriggerconfig',
  method: 'editjobtriggerconfig',
};

export const updateTriggerEpic = ajaxPostEpicFactory(
  UPDATE_TRIGGER_API,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
  CANCEL,
  (_, state) => withAnyVersion.asNull(state.triggers.trigger),
  response => withAnyVersion.asNumber(response),
);

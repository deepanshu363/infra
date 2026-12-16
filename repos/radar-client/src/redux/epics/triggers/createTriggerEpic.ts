import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { withAnyVersion } from '../../slices/triggers/helpers';

export const CREATE_TRIGGER_API: Api = {
  action: 'create',
  controller: 'jobtriggerconfig',
  method: 'jobtriggerconfig',
};

export const createTriggerEpic = ajaxPostEpicFactory(
  CREATE_TRIGGER_API,
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  CANCEL,
  (_, state) => withAnyVersion.asNull(state.triggers.trigger),
  response => withAnyVersion.asNumber(response),
);

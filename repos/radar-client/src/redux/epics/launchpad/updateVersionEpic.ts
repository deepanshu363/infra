import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
} from '../../slices/launchpad';

export const UPDATE_VERSION_API: Api = {
  action: 'update',
  controller: 'component',
  method: 'managecomponentversion',
};

export const updateVersionEpic = ajaxPostEpicFactory(
  UPDATE_VERSION_API,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
  CANCEL,
  (_, state) => state.launchpad.version,
);

import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
} from '../../slices/launchpad';

export const UPDATE_COMPONENT_API: Api = {
  action: 'update',
  controller: 'component',
  method: 'updateconfig',
};

export const updateComponentEpic = ajaxPostEpicFactory(
  UPDATE_COMPONENT_API,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  CANCEL,
  (_, state) => state.launchpad.component,
);

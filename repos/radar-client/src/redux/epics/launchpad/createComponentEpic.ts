import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
} from '../../slices/launchpad';

export const CREATE_COMPONENT_API: Api = {
  action: 'create',
  controller: 'component',
  method: 'createconfig',
};

export const createComponentEpic = ajaxPostEpicFactory(
  CREATE_COMPONENT_API,
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  CANCEL,
  (_, state) => state.launchpad.component,
  response => response.Id,
);

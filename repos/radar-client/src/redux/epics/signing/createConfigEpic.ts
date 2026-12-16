import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
} from '../../slices/signing';

export const CREATE_CONFIG_API: Api = {
  action: 'create',
  controller: 'signing',
  method: 'createconfig',
};

export const createConfigEpic = ajaxPostEpicFactory(
  CREATE_CONFIG_API,
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
  CANCEL,
  (_, state) => state.signing.config,
);

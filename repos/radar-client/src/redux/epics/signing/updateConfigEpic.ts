import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
} from '../../slices/signing';

export const UPDATE_CONFIG_API: Api = {
  action: 'update',
  controller: 'signing',
  method: 'updateconfig',
};

export const updateConfigEpic = ajaxPostEpicFactory(
  UPDATE_CONFIG_API,
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
  CANCEL,
  (_, state) => state.signing.config,
);

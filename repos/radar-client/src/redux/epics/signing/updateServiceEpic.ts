import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
} from '../../slices/signing';

export const UPDATE_SERVICE_API: Api = {
  action: 'update',
  controller: 'signing',
  method: 'updateservice',
};

export const updateServiceEpic = ajaxPostEpicFactory(
  UPDATE_SERVICE_API,
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
  CANCEL,
  (_, state) => state.signing.service,
);

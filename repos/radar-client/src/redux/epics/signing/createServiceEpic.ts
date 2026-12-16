import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
} from '../../slices/signing';

export const CREATE_SERVICE_API: Api = {
  action: 'create',
  controller: 'signing',
  method: 'createservice',
};

export const createServiceEpic = ajaxPostEpicFactory(
  CREATE_SERVICE_API,
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
  CANCEL,
  (_, state) => state.signing.service,
);

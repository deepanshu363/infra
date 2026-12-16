import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { CREATE_TYPE, CREATE_TYPE_FULFILLED, CREATE_TYPE_REJECTED } from '../../slices/signing';

export const CREATE_TYPE_API: Api = {
  action: 'create',
  controller: 'signing',
  method: 'createtype',
};

export const createTypeEpic = ajaxPostEpicFactory(
  CREATE_TYPE_API,
  CREATE_TYPE,
  CREATE_TYPE_FULFILLED,
  CREATE_TYPE_REJECTED,
  CANCEL,
  (_, state) => state.signing.type,
);

import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';

export const CREATE_CREDENTIAL_API: Api = {
  action: 'create',
  controller: 'credential',
  method: 'create',
};

export const createCredentialEpic = ajaxPostEpicFactory(
  CREATE_CREDENTIAL_API,
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.vault.credential,
    ProductId: state.product.id,
  }),
);

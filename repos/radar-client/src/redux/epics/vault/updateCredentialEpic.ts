import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';

export const UPDATE_CREDENTIAL_API: Api = {
  action: 'update',
  controller: 'credential',
  method: 'update',
};

export const updateCredentialEpic = ajaxPostEpicFactory(
  UPDATE_CREDENTIAL_API,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
  CANCEL,
  (_, state) => ({
    ...state.vault.credential,
    ProductId: state.product.id,
  }),
);

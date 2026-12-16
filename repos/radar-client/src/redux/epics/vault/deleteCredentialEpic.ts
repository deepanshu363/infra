import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
} from '../../slices/vault';

export const DELETE_CREDENTIAL_API: Api = {
  action: 'delete',
  controller: 'credential',
  method: 'delete',
};

export const deleteCredentialEpic = ajaxPostEpicFactory(
  DELETE_CREDENTIAL_API,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  CANCEL,
  (payload, state) => ({
    ...payload,
    ProductId: state.product.id,
  }),
  (response, request) => response ?? request,
);

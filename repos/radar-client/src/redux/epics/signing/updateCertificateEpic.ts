import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
} from '../../slices/signing';

export const UPDATE_CERTIFICATE_API: Api = {
  action: 'update',
  controller: 'signing',
  method: 'updatecertificate',
};

export const updateCertificateEpic = ajaxPostEpicFactory(
  UPDATE_CERTIFICATE_API,
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
  CANCEL,
  (_, state) => state.signing.certificate,
);

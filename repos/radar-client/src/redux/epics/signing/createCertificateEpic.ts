import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CERTIFICATE,
  CREATE_CERTIFICATE_FULFILLED,
  CREATE_CERTIFICATE_REJECTED,
} from '../../slices/signing';

export const CREATE_CERTIFICATE_API: Api = {
  action: 'create',
  controller: 'signing',
  method: 'createcertificate',
};

export const createCertificateEpic = ajaxPostEpicFactory(
  CREATE_CERTIFICATE_API,
  CREATE_CERTIFICATE,
  CREATE_CERTIFICATE_FULFILLED,
  CREATE_CERTIFICATE_REJECTED,
  CANCEL,
  (_, state) => state.signing.certificate,
);

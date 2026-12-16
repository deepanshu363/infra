import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
} from '../../slices/signing';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';

export const DELETE_CERTIFICATE_API: Api = {
  action: 'delete',
  controller: 'signing',
  method: 'deletecertificate',
};

export const deleteCertificateEpic = ajaxPostEpicFactory(
  DELETE_CERTIFICATE_API,
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

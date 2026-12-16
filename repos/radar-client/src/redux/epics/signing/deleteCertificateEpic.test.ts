import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
} from '../../slices/signing';
import { deleteCertificateEpic, DELETE_CERTIFICATE_API } from './deleteCertificateEpic';

ajaxPostEpicTester(
  { deleteCertificateEpic },
  DELETE_CERTIFICATE_API,
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
);

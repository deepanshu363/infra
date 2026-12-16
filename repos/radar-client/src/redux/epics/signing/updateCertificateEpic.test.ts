import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
} from '../../slices/signing';
import { updateCertificateEpic, UPDATE_CERTIFICATE_API } from './updateCertificateEpic';

ajaxPostEpicTester(
  { updateCertificateEpic },
  UPDATE_CERTIFICATE_API,
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { certificate: 123 } },
      mapped: 123,
    },
  ],
);

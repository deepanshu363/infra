import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CERTIFICATE,
  CREATE_CERTIFICATE_FULFILLED,
  CREATE_CERTIFICATE_REJECTED,
} from '../../slices/signing';
import { createCertificateEpic, CREATE_CERTIFICATE_API } from './createCertificateEpic';

ajaxPostEpicTester(
  { createCertificateEpic },
  CREATE_CERTIFICATE_API,
  CREATE_CERTIFICATE,
  CREATE_CERTIFICATE_FULFILLED,
  CREATE_CERTIFICATE_REJECTED,
  CANCEL,
  [
    {
      state: { signing: { certificate: 123 } },
      mapped: 123,
    },
  ],
);

import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';
import { createCredentialEpic, CREATE_CREDENTIAL_API } from './createCredentialEpic';

ajaxPostEpicTester(
  { createCredentialEpic },
  CREATE_CREDENTIAL_API,
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  CANCEL,
  [
    {
      state: {
        vault: { credential: { Name: 'DUMMY' } },
        product: { id: 123 },
      },
      mapped: {
        Name: 'DUMMY',
        ProductId: 123,
      },
    },
  ],
);

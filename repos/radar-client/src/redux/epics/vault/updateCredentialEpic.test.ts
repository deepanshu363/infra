import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';
import { updateCredentialEpic, UPDATE_CREDENTIAL_API } from './updateCredentialEpic';

ajaxPostEpicTester(
  { updateCredentialEpic },
  UPDATE_CREDENTIAL_API,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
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

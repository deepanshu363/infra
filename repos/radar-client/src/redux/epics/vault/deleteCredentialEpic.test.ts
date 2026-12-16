import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
} from '../../slices/vault';
import { deleteCredentialEpic, DELETE_CREDENTIAL_API } from './deleteCredentialEpic';

ajaxPostEpicTester(
  { deleteCredentialEpic },
  DELETE_CREDENTIAL_API,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  CANCEL,
  [
    {
      request: {
        Access: null,
        Id: 'DUMMY',
        Available: true,
        Custom: true,
        Description: 'test description',
        Optional: true,
        Secret: null,
        Type: 'usernamePassword',
        Username: 'test user',
      },
      state: {
        product: { id: 123 },
      },
      mapped: {
        Access: null,
        Available: true,
        Custom: true,
        Description: 'test description',
        Id: 'DUMMY',
        Optional: true,
        ProductId: 123,
        Secret: null,
        Type: 'usernamePassword',
        Username: 'test user',
      },
    },
  ],
  [
    {
      request: 'DUMMY' as any,
      mapped: 'DUMMY' as any,
    },
    {
      request: 'IGNORED' as any,
      response: 'DUMMY',
      mapped: 'DUMMY' as any,
    },
  ],
);

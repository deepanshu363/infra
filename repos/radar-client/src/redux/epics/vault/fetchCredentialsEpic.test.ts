import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
} from '../../slices/vault';
import { fetchCredentialsEpic } from './fetchCredentialsEpic';

ajaxGetEpicTester(
  { fetchCredentialsEpic },
  [{ payload: 123, url: 'Credential/All?productId=123' }],
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
  CANCEL,
  [
    {
      state: { product: { id: 123 } },
      mapped: 123,
    },
  ],
);

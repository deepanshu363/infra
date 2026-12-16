import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
} from '../../slices/permissions';
import { fetchAllPermissionsEpic } from './fetchAllPermissionsEpic';

ajaxGetEpicTester(
  { fetchAllPermissionsEpic },
  [
    { url: 'Membership/All?productId=0', payload: 0 },
    { url: 'Membership/All?productId=123', payload: 123 },
  ],
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
  CANCEL,
  [
    {
      state: { product: { id: 123 } },
      mapped: 123,
    },
  ],
);

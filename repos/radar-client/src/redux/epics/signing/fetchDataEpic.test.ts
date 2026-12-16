import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_SIGNING_DATA,
  FETCH_SIGNING_DATA_FULFILLED,
  FETCH_SIGNING_DATA_REJECTED,
} from '../../slices/signing';
import { fetchDataEpic } from './fetchDataEpic';

ajaxGetEpicTester(
  { fetchDataEpic },
  'signing/all',
  FETCH_SIGNING_DATA,
  FETCH_SIGNING_DATA_FULFILLED,
  FETCH_SIGNING_DATA_REJECTED,
);

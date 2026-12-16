import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_SIGNING_DATA,
  FETCH_SIGNING_DATA_FULFILLED,
  FETCH_SIGNING_DATA_REJECTED,
} from '../../slices/signing';

export const fetchDataEpic = ajaxGetEpicFactory(
  'signing/all',
  FETCH_SIGNING_DATA,
  FETCH_SIGNING_DATA_FULFILLED,
  FETCH_SIGNING_DATA_REJECTED,
);

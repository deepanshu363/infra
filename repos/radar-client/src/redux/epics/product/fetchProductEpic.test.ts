import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
} from '../../slices/product';
import { fetchProductEpic } from './fetchProductEpic';

ajaxGetEpicTester(
  { fetchProductEpic },
  [{ url: 'Product/GetProductByShortName?shortName=DUMMY', payload: 'DUMMY' }],
  FETCH_PRODUCT_ID,
  FETCH_PRODUCT_ID_FULFILLED,
  FETCH_PRODUCT_ID_REJECTED,
  CANCEL,
  [],
  [
    {
      request: 'DUMMY',
      response: { ProductID: 123 },
      mapped: 123,
    },
  ],
);

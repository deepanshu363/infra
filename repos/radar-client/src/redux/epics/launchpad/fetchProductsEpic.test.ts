import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_PRODUCTS,
  FETCH_PRODUCTS_FULFILLED,
  FETCH_PRODUCTS_REJECTED,
} from '../../slices/launchpad';
import { fetchProductsEpic } from './fetchProductsEpic';

ajaxGetEpicTester(
  { fetchProductsEpic },
  'product/getAllProducts',
  FETCH_PRODUCTS,
  FETCH_PRODUCTS_FULFILLED,
  FETCH_PRODUCTS_REJECTED,
);

import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DISABLE_PRODUCT,
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
} from '../../slices/product';
import { DISABLE_PRODUCT_API, disableProductEpic } from './disableProductEpic';

ajaxPostEpicTester(
  { disableProductEpic },
  DISABLE_PRODUCT_API,
  DISABLE_PRODUCT,
  DISABLE_PRODUCT_FULFILLED,
  DISABLE_PRODUCT_REJECTED,
);

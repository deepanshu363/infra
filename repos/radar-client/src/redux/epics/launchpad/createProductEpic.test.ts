import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
} from '../../slices/launchpad';
import { CREATE_PRODUCT_API, createProductEpic } from './createProductEpic';

ajaxPostEpicTester(
  { createProductEpic },
  CREATE_PRODUCT_API,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  CANCEL,
  [
    {
      state: { launchpad: { product: { id: 123 } } },
      mapped: { id: 123 },
    },
  ],
  [
    {
      response: { Id: 123 },
      mapped: 123,
    },
  ],
);

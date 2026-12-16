import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
} from '../../slices/permissions';
import { deleteProductGroupEpic, DELETE_PRODUCT_GROUP_API } from './deleteProductGroupEpic';

ajaxPostEpicTester(
  { deleteProductGroupEpic },
  DELETE_PRODUCT_GROUP_API,
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
  CANCEL,
  [
    {
      request: 123,
      mapped: { groupId: 123 },
    },
  ],
);

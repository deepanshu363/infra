import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_REJECTED,
} from '../../slices/products';
import { updateActiveFlagEpic, UPDATE_ACTIVE_FLAG_API } from './updateActiveFlagEpic';

ajaxPostEpicTester(
  { updateActiveFlagEpic },
  UPDATE_ACTIVE_FLAG_API,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_REJECTED,
  undefined,
  [
    {
      request: { ProductID: 1501, Active: true },
      mapped: { ProductID: 1501, Active: 1 },
    },
    {
      request: { ProductID: 1501, Active: false },
      mapped: { ProductID: 1501, Active: 0 },
    },
  ],
);

import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_REJECTED,
} from '../../slices/products';
import { updateCanKeepEpic, UPDATE_CAN_KEEP_API } from './updateCanKeepEpic';

ajaxPostEpicTester(
  { updateCanKeepEpic },
  UPDATE_CAN_KEEP_API,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_REJECTED,
);

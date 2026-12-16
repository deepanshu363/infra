import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_REJECTED,
} from '../../slices/products';
import { updateVmSizeEpic, UPDATE_VM_SIZE_API } from './updateVmSizeEpic';

ajaxPostEpicTester(
  { updateVmSizeEpic },
  UPDATE_VM_SIZE_API,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_REJECTED,
);

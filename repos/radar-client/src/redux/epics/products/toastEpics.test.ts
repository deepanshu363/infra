import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_REJECTED,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_REJECTED,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_REJECTED,
} from '../../slices/products';
import { toastEpics } from './toastEpics';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ UPDATE_CAN_KEEP_PENDING }),
  createSuccessToastTest({ UPDATE_CAN_KEEP_FULFILLED }, 'product', 'updated'),
  createErrorToastTest({ UPDATE_CAN_KEEP_REJECTED }, 'product', 'updating'),
  createCloseAllToastsTest({ UPDATE_VM_SIZE_PENDING }),
  createSuccessToastTest({ UPDATE_VM_SIZE_FULFILLED }, 'product', 'updated'),
  createErrorToastTest({ UPDATE_VM_SIZE_REJECTED }, 'product', 'updating'),
  createCloseAllToastsTest({ UPDATE_ACTIVE_FLAG_PENDING }),
  createSuccessToastTest({ UPDATE_ACTIVE_FLAG_FULFILLED }, 'product', 'updated'),
  createErrorToastTest({ UPDATE_ACTIVE_FLAG_REJECTED }, 'product', 'updating'),
]);

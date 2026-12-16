import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_REJECTED,
} from '../../slices/products';

export const UPDATE_VM_SIZE_API: Api = {
  action: 'update max vm size',
  controller: 'product',
  method: 'updatemaxvmsize',
};

export const updateVmSizeEpic = ajaxPostEpicFactory(
  UPDATE_VM_SIZE_API,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);

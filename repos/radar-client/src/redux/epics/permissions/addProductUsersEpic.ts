import { CANCEL } from '../../actions/cancel';
import {
  ajaxPostEpicFactory,
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
} from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import {
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
} from '../../slices/permissions';

export const ADD_PRODUCT_USERS_API: Api = {
  action: 'add',
  controller: 'membership',
  method: 'adduserstoproduct',
};

export const addProductUsersEpic = ajaxPostEpicFactory(
  ADD_PRODUCT_USERS_API,
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
